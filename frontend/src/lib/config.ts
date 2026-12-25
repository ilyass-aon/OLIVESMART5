export const SERVICE_URLS = {
  farmHarvest: process.env.NEXT_PUBLIC_FARM_HARVEST_URL || "http://localhost:18081",
  dataFeature: process.env.NEXT_PUBLIC_DATA_FEATURE_URL || "http://localhost:8082",
  forecastPlanning: process.env.NEXT_PUBLIC_FORECAST_PLANNING_URL || "http://localhost:8083",
  mlWorker: process.env.NEXT_PUBLIC_ML_WORKER_URL || "http://localhost:8090",
};
