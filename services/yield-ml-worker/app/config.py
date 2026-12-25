import os


class Settings:
    JWT_PUBLIC_KEY_PATH: str = os.getenv("JWT_PUBLIC_KEY_PATH", "/run/keys/public.pem")
    DATA_FEATURE_URL: str = os.getenv(
        "DATA_FEATURE_URL", "http://data-feature-service:8082/api/data/training-dataset"
    )
    MODEL_DIR: str = os.getenv("MODEL_DIR", "/app/models")
    RABBITMQ_HOST: str = os.getenv("RABBITMQ_HOST", "rabbitmq")
    RABBITMQ_PORT: int = int(os.getenv("RABBITMQ_PORT", "5672"))
    RABBITMQ_USER: str = os.getenv("RABBITMQ_DEFAULT_USER", "olivesmart")
    RABBITMQ_PASS: str = os.getenv("RABBITMQ_DEFAULT_PASS", "olivesmart_mq")
    RABBITMQ_EXCHANGE: str = os.getenv("RABBITMQ_EXCHANGE", "olive.events")
    RABBITMQ_DLQ_EXCHANGE: str = os.getenv("RABBITMQ_DLQ_EXCHANGE", "olive.dlq.exchange")
    RABBITMQ_REQUEST_QUEUE: str = os.getenv("RABBITMQ_REQUEST_QUEUE", "ml-worker.forecast-requested")
    ENABLE_CONSUMER: bool = os.getenv("ENABLE_CONSUMER", "true").lower() == "true"

    # Decoupage temporel fixe (ne pas ajuster pour optimiser les scores)
    TRAIN_END_YEAR: int = int(os.getenv("TRAIN_END_YEAR", "2012"))
    CAL_END_YEAR: int = int(os.getenv("CAL_END_YEAR", "2017"))
    MIN_TRAINING_ROWS: int = int(os.getenv("MIN_TRAINING_ROWS", "50"))


settings = Settings()
