import json
import logging
import threading
import time
import uuid
from datetime import datetime, timezone

import pika

from app.config import settings
from app.ml_pipeline import YieldModelService

logger = logging.getLogger("yield-ml-worker.consumer")


class ForecastConsumer(threading.Thread):
    def __init__(self, model_service: YieldModelService):
        super().__init__(daemon=True)
        self.model_service = model_service
        self._stop_event = threading.Event()

    def stop(self) -> None:
        self._stop_event.set()

    def run(self) -> None:
        while not self._stop_event.is_set():
            try:
                credentials = pika.PlainCredentials(settings.RABBITMQ_USER, settings.RABBITMQ_PASS)
                params = pika.ConnectionParameters(
                    host=settings.RABBITMQ_HOST,
                    port=settings.RABBITMQ_PORT,
                    credentials=credentials,
                    heartbeat=60,
                )
                connection = pika.BlockingConnection(params)
                channel = connection.channel()

                channel.exchange_declare(exchange=settings.RABBITMQ_EXCHANGE, exchange_type="topic", durable=True)
                channel.exchange_declare(exchange=settings.RABBITMQ_DLQ_EXCHANGE, exchange_type="direct", durable=True)
                channel.queue_declare(
                    queue=settings.RABBITMQ_REQUEST_QUEUE,
                    durable=True,
                    arguments={
                        "x-dead-letter-exchange": settings.RABBITMQ_DLQ_EXCHANGE,
                        "x-dead-letter-routing-key": "olive.dlq",
                    },
                )
                channel.queue_bind(
                    queue=settings.RABBITMQ_REQUEST_QUEUE,
                    exchange=settings.RABBITMQ_EXCHANGE,
                    routing_key="forecast.requested",
                )
                channel.basic_qos(prefetch_count=1)
                channel.basic_consume(queue=settings.RABBITMQ_REQUEST_QUEUE, on_message_callback=self._on_message)
                logger.info("Consumer RabbitMQ pret sur %s", settings.RABBITMQ_REQUEST_QUEUE)
                channel.start_consuming()
            except Exception as exc:
                logger.warning("Connexion RabbitMQ interrompue (%s), nouvelle tentative dans 5s", exc)
                time.sleep(5)

    def _on_message(self, channel, method, properties, body) -> None:
        try:
            payload = json.loads(body.decode("utf-8"))
            forecast_id = payload["forecastId"]
            parcel_id = payload["parcelId"]
            features = payload["features"]

            try:
                pred = self.model_service.predict(features)
                result_event = {
                    "eventId": str(uuid.uuid4()),
                    "occurredAt": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
                    "forecastId": forecast_id,
                    "parcelId": parcel_id,
                    "status": "TERMINE",
                    "predictedYieldKgHa": pred["predictedYieldKgHa"],
                    "lowerBound90": pred["lowerBound90"],
                    "upperBound90": pred["upperBound90"],
                    "shapValues": pred["shapValues"],
                    "modelVersion": pred["modelVersion"],
                    "errorMessage": None,
                }
            except Exception as pred_exc:
                result_event = {
                    "eventId": str(uuid.uuid4()),
                    "occurredAt": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
                    "forecastId": forecast_id,
                    "parcelId": parcel_id,
                    "status": "ECHEC",
                    "predictedYieldKgHa": None,
                    "lowerBound90": None,
                    "upperBound90": None,
                    "shapValues": None,
                    "modelVersion": self.model_service.model_version,
                    "errorMessage": str(pred_exc),
                }

            channel.basic_publish(
                exchange=settings.RABBITMQ_EXCHANGE,
                routing_key="forecast.completed",
                body=json.dumps(result_event).encode("utf-8"),
                properties=pika.BasicProperties(content_type="application/json", delivery_mode=2),
            )
            channel.basic_ack(delivery_tag=method.delivery_tag)
        except Exception as exc:
            logger.exception("Erreur traitement forecast.requested: %s", exc)
            channel.basic_nack(delivery_tag=method.delivery_tag, requeue=False)
