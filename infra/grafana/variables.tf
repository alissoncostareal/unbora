variable "metrics_datasource" {
  description = "Nome da fonte de metricas (Prometheus) no Grafana."
  type        = string
}

variable "alert_email" {
  description = "Quem recebe os alertas."
  type        = string
  sensitive   = true
}
