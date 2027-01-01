# Backup do banco

Roda todo dia às 4h20 no servidor (`/etc/cron.d/unbora-backup`) e registra em `/var/log/unbora-backup.log`.

- `diario/`: tudo menos os lugares do catálogo. Fica 30 dias.
- `completo/`: o banco inteiro, aos domingos. Fica 21 dias.

As fotos enviadas pelas pessoas não entram: elas já ficam no R2, no bucket `unbora-fotos`.

A cópia é cifrada com `unbora-backup.crt`. Só quem tem `unbora-backup.key` abre. Essa chave fica com o dono, fora do servidor e do repositório. **Sem ela não há como restaurar.**

## Fazer um backup agora

```
unbora-backup            # diario
unbora-backup completo   # banco inteiro
```

## Restaurar

1. Baixe o arquivo do bucket `unbora-backup` no painel da Cloudflare.
2. Abra com a chave do dono:
   ```
   openssl cms -decrypt -inform DER -binary -in ARQUIVO.dump.cms -inkey unbora-backup.key -out unbora.dump
   ```
3. Restaure primeiro num banco vazio e confira as contagens:
   ```
   createdb unbora_conferir
   pg_restore --no-owner -d unbora_conferir unbora.dump
   ```
4. Só depois troque o banco em uso.

O backup diário traz as tabelas do catálogo vazias. O catálogo importa os lugares de novo conforme as cidades são procuradas.
