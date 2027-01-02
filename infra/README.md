# Infraestrutura como código

| O quê | Onde |
|---|---|
| Cloudflare do Unbora: DNS, DMARC, HTTPS, buckets de fotos e backup | `infra/cloudflare` (Terraform) |
| Grafana do Unbora: painel e alertas | `infra/grafana` (Terraform) |
| Serviços no cluster | `k8s/vps` (manifestos, aplicados pelo deploy) |
| Deploy e backup no servidor | `deploy/vps` |

A conta da Cloudflare e o servidor são os mesmos do PartiuMenu. **Nada do PartiuMenu entra aqui.**

Os recursos já existem. Os blocos `import` trazem cada um para o Terraform sem recriar.

## Primeira vez

1. Na Cloudflare, crie um token de API só para a zona `unbora.com.br` e para o R2: Zone DNS Edit, Zone Settings Edit, Workers R2 Storage Edit.
2. Crie o bucket privado `unbora-terraform` e uma chave do R2 que só acesse esse bucket.
3. No terminal, sem gravar em arquivo do projeto:

```bash
export CLOUDFLARE_API_TOKEN=...
export AWS_ACCESS_KEY_ID=...
export AWS_SECRET_ACCESS_KEY=...
export TF_VAR_account_id=...

cd infra/cloudflare
terraform init -backend-config='endpoints={s3="https://'$TF_VAR_account_id'.r2.cloudflarestorage.com"}'
terraform plan
```

O primeiro `plan` deve mostrar 10 recursos para importar, 1 para criar (a validade dos backups, que o provedor não importa e grava igual à atual) e **nenhum para destruir**. Se aparecer `destroy` ou `replace`, não aplique.

## Grafana

A API e o catálogo enviam as métricas por OTLP. Sem as chaves, o envio fica desligado.

1. No Grafana Cloud, em **Connections, OpenTelemetry**, gere o token. Guarde no ambiente `production` do GitHub:
   - `OTLP_METRICS_URL`: o endereço mostrado, terminado em `/otlp/v1/metrics`
   - `OTLP_METRICS_AUTH`: `Basic` seguido do código mostrado
2. Em **Administration, Service accounts**, crie uma conta com papel Editor e um token.
3. Aplique o painel e os alertas, com as mesmas chaves do R2 da seção anterior:

```bash
export GRAFANA_URL=https://SUA-CONTA.grafana.net
export GRAFANA_AUTH=...
export TF_VAR_metrics_datasource=grafanacloud-SUA-CONTA-prom
export TF_VAR_alert_email=...

cd infra/grafana
terraform init -backend-config='endpoints={s3="https://'$TF_VAR_account_id'.r2.cloudflarestorage.com"}'
terraform apply
```

Os alertas avisam por e-mail: API sem sinal, parte do sistema parada, erros acima de 5%, lentidão, memória e fila do banco. Eles não mexem na política de avisos da conta.

## Sentry

Um projeto para cada parte: `unbora-api`, `unbora-catalogo`, `unbora-site`, `unbora-painel`, `unbora-lojista` e `unbora-app`. Vão só erros, sem dado pessoal. O DSN fica no código porque só permite enviar.

## Dia a dia

`terraform plan`, conferir, `terraform apply`. Os buckets têm `prevent_destroy`.

O CI confere formato e validade. Ele não aplica nada: não tem as chaves.
