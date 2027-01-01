#!/usr/bin/env bash
# Backup do banco do Unbora no Cloudflare R2 (bucket fechado unbora-backup).
# Todo dia vai tudo menos os lugares, que dao para importar de novo. Aos domingos vai o banco inteiro.
# A copia e cifrada com a chave publica: o servidor nao consegue abrir. Como restaurar: LEIA-ME.md, nesta pasta.
# O R2 apaga sozinho: diario/ depois de 30 dias, completo/ depois de 21.
set -euo pipefail
umask 077

log() { echo "[$(date -u +%Y-%m-%dT%H:%M:%SZ)] $*"; }
ENV_FILE=/etc/unbora-backup.env
if [ ! -r "$ENV_FILE" ]; then
  log "ERRO: falta $ENV_FILE. Nenhum backup foi feito."
  exit 1
fi
# R2_ENDPOINT, R2_BUCKET, R2_ACCESS_KEY, R2_SECRET_KEY
. "$ENV_FILE"

WORK=$(mktemp -d /var/tmp/unbora-backup.XXXXXX)
trap 'rm -rf "$WORK"' EXIT
# aparece em Sistema, no admin
report() {
  timeout 60 kubectl -n unbora exec postgres-0 -- sh -c "psql -q -U \"\$POSTGRES_USER\" -d \"\$POSTGRES_DB\" -c \"
    INSERT INTO job_runs (name, ok, detail, at) VALUES ('backup', $1, '$2', now())
    ON CONFLICT (name) DO UPDATE SET ok = excluded.ok, detail = excluded.detail, at = excluded.at\"" || log "AVISO: o resultado nao foi registrado no banco."
}
trap 'log "ERRO: o backup falhou na linha $LINENO."; report false "falhou"' ERR

KIND=diario
SKIP="--exclude-table-data=catalog_place --exclude-table-data=catalog_region"
if [ "$(date -u +%u)" = 7 ] || [ "${1:-}" = completo ]; then KIND=completo; SKIP=""; fi
NAME="$KIND/unbora-$(date -u +%Y%m%dT%H%M%SZ).dump.cms"

timeout 900 kubectl -n unbora exec postgres-0 -- sh -c "pg_dump -Fc $SKIP -U \"\$POSTGRES_USER\" \"\$POSTGRES_DB\"" > "$WORK/db.dump"
# um arquivo cortado no meio nao passa daqui
# (le a entrada ate o fim antes de conferir: se o pg_restore fecha antes, o kubectl fica preso)
TABLES=$(timeout 300 kubectl -n unbora exec -i postgres-0 -- sh -c \
  'cat > /tmp/backup-check && pg_restore --list /tmp/backup-check; rm -f /tmp/backup-check' \
  < "$WORK/db.dump" | grep -c ' TABLE DATA ')
[ "$TABLES" -ge 10 ]

openssl cms -encrypt -binary -stream -aes-256-cbc -outform DER -in "$WORK/db.dump" -out "$WORK/db.cms" /etc/unbora-backup.crt
rm -f "$WORK/db.dump"

# as chaves vao por arquivo, para nao aparecerem na lista de processos
printf 'user = "%s:%s"\n' "$R2_ACCESS_KEY" "$R2_SECRET_KEY" > "$WORK/curl"
r2() { curl -fsS --retry 3 --max-time 900 -K "$WORK/curl" --aws-sigv4 aws:amz:auto:s3 "$@"; }
r2 -T "$WORK/db.cms" "$R2_ENDPOINT/$R2_BUCKET/$NAME"
SENT=$(stat -c %s "$WORK/db.cms")
STORED=$(r2 -I "$R2_ENDPOINT/$R2_BUCKET/$NAME" | tr -d '\r' | awk 'tolower($1)=="content-length:"{print $2}')
[ "$SENT" = "$STORED" ]

log "OK $NAME, $TABLES tabelas, $SENT bytes"
report true "$KIND, $((SENT / 1048576)) MB"
