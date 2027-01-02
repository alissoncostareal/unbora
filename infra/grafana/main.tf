data "grafana_data_source" "metrics" {
  name = var.metrics_datasource
}

resource "grafana_folder" "unbora" {
  title = "Unbora"
}

resource "grafana_dashboard" "overview" {
  folder      = grafana_folder.unbora.uid
  config_json = templatefile("${path.module}/overview.json", { datasource = data.grafana_data_source.metrics.uid })
  overwrite   = true
}
