#!/usr/bin/env bash
# 校园外卖订餐系统（乐享外卖）Linux 服务器 MySQL 备份与恢复脚本（第 7 组）
# 用法:
#   ./backup_restore.sh backup          # 全量一致性热备（可加入 crontab 每日凌晨自动执行）
#   ./backup_restore.sh schema          # 仅结构与视图/触发器/存储过程备份
#   ./backup_restore.sh restore <file>  # 从指定 .sql 备份恢复
set -euo pipefail

DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-3306}"
DB_NAME="${DB_NAME:-waimai_db}"
DB_USER="${DB_USER:-root}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKUP_DIR="${SCRIPT_DIR}/backups"
mkdir -p "${BACKUP_DIR}"

ACTION="${1:-help}"
TS="$(date +%Y%m%d_%H%M%S)"

case "${ACTION}" in
  backup)
    OUT="${BACKUP_DIR}/${DB_NAME}_full_${TS}.sql"
    mysqldump -h "${DB_HOST}" -P "${DB_PORT}" -u "${DB_USER}" -p       --single-transaction --routines --triggers --events --default-character-set=utf8mb4       --databases "${DB_NAME}" > "${OUT}"
    echo "[OK] Full backup saved: ${OUT}"
    find "${BACKUP_DIR}" -name "${DB_NAME}_full_*.sql" -mtime +14 -delete 2>/dev/null || true
    ;;
  schema)
    OUT="${BACKUP_DIR}/${DB_NAME}_schema_${TS}.sql"
    mysqldump -h "${DB_HOST}" -P "${DB_PORT}" -u "${DB_USER}" -p       --no-data --routines --triggers --events --default-character-set=utf8mb4       --databases "${DB_NAME}" > "${OUT}"
    echo "[OK] Schema backup saved: ${OUT}"
    ;;
  restore)
    FILE="${2:-}"
    if [[ -z "${FILE}" || ! -f "${FILE}" ]]; then
      echo "Usage: $0 restore <backup_file.sql>" >&2
      exit 1
    fi
    mysql -h "${DB_HOST}" -P "${DB_PORT}" -u "${DB_USER}" -p --default-character-set=utf8mb4 < "${FILE}"
    echo "[OK] Restored ${DB_NAME} from ${FILE}"
    ;;
  *)
    echo "Usage: $0 {backup|schema|restore <file.sql>}"
    exit 1
    ;;
esac
