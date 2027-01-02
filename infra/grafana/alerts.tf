locals {
  alerts = {
    api_down = {
      title   = "API sem dar sinal"
      expr    = "absent(jvm_info{job=\"unbora-api\"})"
      above   = 0
      wait    = "5m"
      summary = "A API do Unbora nao envia metricas ha 5 minutos: pode estar fora do ar."
    }
    part_down = {
      title   = "Parte do sistema parada"
      expr    = "1 - unbora_part_up{job=\"unbora-api\"}"
      above   = 0
      wait    = "5m"
      summary = "{{ $labels.part }} nao responde ha 5 minutos."
    }
    errors = {
      title   = "Muitos erros na API"
      expr    = "100 * sum(rate(http_server_requests_milliseconds_count{job=\"unbora-api\",status=~\"5..\"}[10m])) / sum(rate(http_server_requests_milliseconds_count{job=\"unbora-api\"}[10m]))"
      above   = 5
      wait    = "5m"
      summary = "Mais de 5% dos pedidos falharam nos ultimos 10 minutos."
    }
    slow = {
      title   = "API lenta"
      expr    = "histogram_quantile(0.95, sum by (le) (rate(http_server_requests_milliseconds_bucket{job=\"unbora-api\"}[10m])))"
      above   = 5000
      wait    = "10m"
      summary = "5% dos pedidos levam mais de 5 segundos."
    }
    memory = {
      title   = "API quase sem memoria"
      expr    = "100 * sum(jvm_memory_used_bytes{job=\"unbora-api\",area=\"heap\"}) / sum(jvm_memory_max_bytes{job=\"unbora-api\",area=\"heap\"} > 0)"
      above   = 92
      wait    = "10m"
      summary = "Mais de 92% da memoria em uso ha 10 minutos."
    }
    database = {
      title   = "Fila para usar o banco"
      expr    = "max(hikaricp_connections_pending{job=\"unbora-api\"})"
      above   = 0
      wait    = "3m"
      summary = "Pedidos esperam conexao com o banco ha 3 minutos."
    }
  }
}

resource "grafana_contact_point" "team" {
  name = "Equipe Unbora"

  email {
    addresses = [var.alert_email]
  }
}

resource "grafana_rule_group" "unbora" {
  name             = "Unbora"
  folder_uid       = grafana_folder.unbora.uid
  interval_seconds = 60

  dynamic "rule" {
    for_each = local.alerts

    content {
      name      = rule.value.title
      condition = "limit"
      for       = rule.value.wait
      # sem trafego nao ha o que avisar; API fora do ar tem alerta proprio
      no_data_state  = "OK"
      exec_err_state = "Error"
      annotations    = { summary = rule.value.summary }

      data {
        ref_id         = "value"
        datasource_uid = data.grafana_data_source.metrics.uid

        relative_time_range {
          from = 600
          to   = 0
        }

        model = jsonencode({
          refId   = "value"
          expr    = rule.value.expr
          instant = true
        })
      }

      data {
        ref_id         = "limit"
        datasource_uid = "__expr__"

        relative_time_range {
          from = 0
          to   = 0
        }

        model = jsonencode({
          refId      = "limit"
          type       = "threshold"
          expression = "value"
          conditions = [{ evaluator = { type = "gt", params = [rule.value.above] } }]
        })
      }

      # direto na regra: nao mexe na politica de avisos da conta, que e dividida com outro projeto
      notification_settings {
        contact_point = grafana_contact_point.team.name
      }
    }
  }
}
