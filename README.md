# Berry Hunt

《Berry Hunt》是一款 2D 横版搜打撤（Loot-Shoot-Extract）类游戏，核心体验类似《逃离塔科夫》，结合肉鸽元素和随机地图生成。当前为 MVP0 阶段。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 25、Spring Boot 4.2.1、MyBatis-Plus 3.5.19、Sa-Token 1.46.0、MapStruct 1.6.3、Lombok、Log4j2 |
| 游戏前端 | Phaser 3.80.1、TypeScript、Vite、zustand(vanilla) |
| 管理后台 | Vue 3.5 + TypeScript + Vite + Naive UI + Pinia |
| 数据库 | PostgreSQL 15/16（Flyway 管理 schema，迁移脚本在 `backend/src/main/resources/db/migration/`） |

## 目录结构

```
backend/                  # Spring Boot 后端
  src/main/java/com/berry/backend/
    common/               # 基础能力：BaseEntity、Result、异常、缓存、常量、事件、BaseRepository、JsonbTypeHandler
    config/               # Sa-Token / MyBatis-Plus / CORS / WebSocket
    modules/system/       # 用户、角色、权限、登录注册（含 domain 领域模型）
    modules/game/         # 游戏核心：存档、配置表、角色属性、藏身处
  src/main/resources/
    application.yml       # 公共配置（默认 profile: postgres）
    application-postgres.yml  # PostgreSQL 数据源 / Druid / Flyway
    db/migration/         # Flyway 数据库迁移脚本
      V1__init_schema.sql # PostgreSQL 全量建表（JSONB + 审计/乐观锁字段）
frontend-game/            # Phaser 游戏客户端
  src/scenes/             # BootScene / MenuScene / HideoutScene / GameScene
  src/core/               # GameManager / NetworkManager / SaveManager / InputManager
  src/stores/             # zustand vanilla 状态管理
frontend-mng/             # Vue 3 管理后台
  src/views/              # 用户/角色/权限等页面
docs/                     # 设计文档（架构、模拟层、数据库迁移、技术选型等）
AGENTS.md                 # 编码规范（分层、Entity/Domain 边界、MapStruct、异常、PostgreSQL 规范等）
```

## 快速开始

前置要求：JDK 25、Maven、Node.js ≥ 22、PostgreSQL 15/16。

### 后端

```bash
# 确保使用 JDK 25（本机已装 Homebrew OpenJDK 25 时示例）
export JAVA_HOME=/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"

# 1. 创建数据库（Flyway 会在启动时自动建表）
createdb -U postgres berry

# 2. 启动后端（默认连接 localhost:5432/berry，账号 postgres/postgres，可用环境变量覆盖）
cd backend && mvn spring-boot:run
# 默认 8080，PostgreSQL profile

# 可用环境变量：DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD
```

开发阶段当前不需要保留任何数据：如果修改了 Flyway 迁移脚本/配置 seed 导致 checksum 冲突或旧配置缺字段，直接重置本地库即可（下次启动会重新执行 V1/V2 并生成最新配置缓存）：

```bash
./backend/scripts/reset-dev-db.sh
```

### 游戏前端

```bash
cd frontend-game && npm install && npm run dev
# 默认 5173
```

### 管理后台

```bash
cd frontend-mng && npm install && npm run dev
# 默认 5174
```
