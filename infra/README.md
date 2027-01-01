# Infraestrutura como código

| O quê | Onde |
|---|---|
| Cloudflare do Unbora: DNS, DMARC, HTTPS, buckets de fotos e backup | `infra/cloudflare` (Terraform) |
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

## Dia a dia

`terraform plan`, conferir, `terraform apply`. Os buckets têm `prevent_destroy`.

O CI confere formato e validade. Ele não aplica nada: não tem as chaves.
