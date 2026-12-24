#!/usr/bin/env bash
# 开发环境重置数据库：修改 Flyway 迁移脚本/种子数据后，直接清库让 Flyway 重新执行 V1/V2。
# 默认连接 localhost:5432 / berry / postgres / postgres，可通过 DB_* 环境变量覆盖。
set -euo pipefail

DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-5432}"
DB_USER="${DB_USER:-postgres}"
DB_PASSWORD="${DB_PASSWORD:-postgres}"
DB_NAME="${DB_NAME:-berry}"

export PGPASSWORD="$DB_PASSWORD"

echo "[reset-dev-db] dropping database ${DB_NAME} on ${DB_HOST}:${DB_PORT} ..."
dropdb -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" --if-exists --force "$DB_NAME"

echo "[reset-dev-db] creating database ${DB_NAME} ..."
createdb -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USER" "$DB_NAME"

echo "[reset-dev-db] done. 下次启动后端会由 Flyway 重新执行全部迁移与配置 seed。"
