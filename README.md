# Berry Hunt

《Berry Hunt》是一款 2D 横版搜打撤（Loot-Shoot-Extract）类游戏，核心体验类似《逃离塔科夫》，结合肉鸽元素和随机地图生成。当前为 MVP0 阶段。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 8、Spring Boot 2.7.18、MyBatis-Plus 3.5.3.2、Sa-Token 1.40.0、MapStruct 1.5.5.Final、Lombok、Log4j2 |
| 游戏前端 | Phaser 3.80.1、TypeScript、Vite、zustand(vanilla) |
| 管理后台 | Vue 3.5 + TypeScript + Vite + Naive UI + Pinia |
| 数据库 | PostgreSQL 15/16（Flyway 管理 schema，迁移脚本在 `backend/src/main/resources/db/migration/`） |

## 目录结构

```
backend/                  # Spring Boot 后端
  src/main/java/com/berry/backend/
    common/               # 基础能力：BaseEntity、Result、异常、缓存、常量、事件、BaseRepository
    config/               # Sa-Token / MyBatis-Plus / CORS / WebSocket
    modules/system/       # 用户、角色、权限、登录注册、文件管理
    modules/game/         # 游戏核心：存档、配置表、角色属性、藏身处
frontend-game/            # Phaser 游戏客户端
  src/scenes/             # BootScene / MenuScene / HideoutScene / GameScene
  src/core/               # GameManager / NetworkManager / SaveManager / InputManager
  src/stores/             # zustand vanilla 状态管理
frontend-mng/             # Vue 3 管理后台
  src/views/              # 用户/角色/权限/文件管理页面
backend/src/main/resources/db/migration/   # Flyway 数据库迁移脚本
  V1__init_schema.sql     # PostgreSQL 全量建表
Agent.md                  # 编码规范（分层、MapStruct、异常体系、Repository 规范等）
```

## 快速开始

前置要求：JDK 8、Maven、Node.js ≥ 22、PostgreSQL 15/16。

### 后端

```bash
# 1. 创建数据库（Flyway 会在启动时自动建表）
createdb -U postgres berry

# 2. 启动后端（默认连接 localhost:5432/berry，账号 postgres/postgres，可用环境变量覆盖）
cd backend && mvn spring-boot:run
# 默认 8080，PostgreSQL  profile

# 可用环境变量：DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD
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