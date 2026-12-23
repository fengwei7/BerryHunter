# Berry Backend 编码规范（Agent 参考）

## 一、技术栈

- Java 25（LTS）
- Spring Boot 4.2.1（Jakarta EE 11）
- MyBatis-Plus 3.5.19（`mybatis-plus-spring-boot4-starter` + `mybatis-plus-jsqlparser`）
- Sa-Token 1.46.0（`sa-token-spring-boot4-starter`）
- 数据库：PostgreSQL 15/16，Flyway 管理 schema（`backend/src/main/resources/db/migration/`）
- 连接池：Druid 1.2.28（`druid-spring-boot-4-starter`）
- JSON：Jackson 3（`tools.jackson.databind.*`）
- DTO/VO 转换：MapStruct 1.6.3
- 校验/Web API：Jakarta（`jakarta.validation.*`、`jakarta.servlet.*`）
- 日志：Log4j2
- 包路径注意：MyBatis-Plus 3.5.19 的 `IService` / `ServiceImpl` 位于 `com.baomidou.mybatisplus.spring.service.*` / `com.baomidou.mybatisplus.spring.service.impl.*`

## 二、分层规范

严格五层，禁止越级调用：

```
Controller
    ↓
Service（接口）
    ↓
ServiceImpl（实现）
    ↓
Repository（仓储）
    ↓
Mapper（DAO）
```

### 2.1 Mapper

- **只继承 `BaseMapper<T>`**，职责单一：定义与数据库的映射关系。
- **禁止在 Mapper 中写业务查询逻辑**（即常规 CRUD 查询不应使用 `@Select`）。
- `@Select` / `@Update` 仅允许用于 lambdaQuery 无法表达的场景（如 `UPDATE ... SET seq = seq + 1` 的行锁递增、复杂原生统计等）。

### 2.2 Repository

- 注入 Mapper，**所有查询必须用 `Wrappers.lambdaQuery()` 封装**。
- 对外提供语义化方法名：`findByXxx`、`findByYyy`、`searchXxx`、`save`、`deleteById` 等。
- 空集合兜底：`if (ids == null || ids.isEmpty()) return Collections.emptyList();`
- 多个 Repository 存在公共方法（`findById`、`findByIds`、`save`、`deleteById`、`findAll`、`deleteAll` 等）时，**提取泛型基类** `BaseRepository<M extends BaseMapper<T>, T>` 到 `common/repository/`，各模块 Repository 直接继承。

### 2.3 Service / ServiceImpl

- Service 定义接口，ServiceImpl 实现。
- **能用 `IService<T>` 就不要自己写 Service**。只有需要自定义业务方法时，才手写 `Service` + `ServiceImpl`。
  - 当前 MyBatis-Plus 3.5.19 的 `IService<T>` 从 `com.baomidou.mybatisplus.spring.service.IService` 引入，`ServiceImpl` 从 `com.baomidou.mybatisplus.spring.service.impl.ServiceImpl` 引入。
- ServiceImpl 注入 Repository，不直接注入 Mapper。
- 业务校验抛 `BusinessException`（含 `ErrorCode` 枚举），Controller 不 try-catch，由 `GlobalExceptionHandler` 统一处理。
- 写操作标注 `@Transactional(rollbackFor = Exception.class)`。

### 2.4 Controller

- **只做两件事**：参数校验（`@Valid`）+ 调用 Service，返回 `Result<T>`。
- **禁止写任何业务逻辑**：空判断、乐观锁检测、状态校验、枚举转换等全部放在 Service 层。
- 禁止在 Controller 中直接操作 Repository 或 Mapper。
- API 路径前缀统一使用 `ApiConstants.API`（值为 `/api`）。
- 入参用 `@RequestBody @Valid DTO`，出参用 `VO`。
- 异常由 Service 层抛出，`GlobalExceptionHandler` 统一处理；Controller 不 try-catch，不做任何异常分支判断。

## 三、数据对象严格区分

| 类型 | 用途 | 位置 | 约束 |
|------|------|------|------|
| **Entity** | 数据库实体 | `entity/` | 只映射表字段，**不加业务方法/领域行为**（如 enable/disable/remove/isBuiltIn 等状态方法） |
| **Domain** | 领域模型 | `domain/` | 承载充血领域行为与业务规则校验（如 `User`、`Role`、`Permission`），通过 `UserDomainAssembler` 与 Entity 转换 |
| **DTO** | 接口入参 | `dto/` | 用于 `@RequestBody`，可配 `@Valid`（`jakarta.validation`） |
| **VO** | 接口出参 | `vo/` | 扁平化、按需组装，不暴露内部 ID |
| **Convert** | Entity/DTO → VO 转换 | `convert/` | MapStruct `@Mapper(componentModel = "spring")` |

- **禁止**在 Controller 中定义内部类 DTO/VO。
- **禁止**在 VO/Entity/DTO 中手写 `static from()` 转换方法。
- Convert 层使用 **MapStruct** 自动生成映射代码；批量预取和复杂业务逻辑由 Service 完成，Convert 只负责字段映射。

## 四、MapStruct 规范

所有 Entity ↔ DTO ↔ VO 的转换**必须使用 MapStruct**，禁止手写 setter 映射。

### 4.1 Mapper 定义

```java
@Mapper(componentModel = "spring")
public interface GameConvert {

    @Mapping(source = "hideout.rubles", target = "rubles")
    @Mapping(source = "character.healthMax", target = "healthMax")
    HideoutVO toHideoutVO(PlayerHideout hideout, PlayerCharacter character);
}
```

- 使用 `@Mapper(componentModel = "spring")`，MapStruct 自动生成 Spring Bean。
- 多源参数映射：直接声明多个 source 参数，字段名冲突时用 `@Mapping(source = "paramName.field", target = "field")` 显式指定。
- 枚举 → 原始值：用 `@Mapping(source = "enumField.value", target = "field")`。

### 4.2 与批量预取的结合

复杂场景（如需要批量查询关联数据、条件注入、JSON 解析）拆分为两步：

1. **Service 层**：批量预取所有关联数据（users、roles 等），组装成 Map。
2. **MapStruct Mapper**：只做纯字段映射；如需外部数据，通过参数传入，不在 Mapper 中直接调 Repository。

```java
// Service：预取数据
Map<Long, SysUser> users = sysUserRepository.findByIds(userIds).stream()...

// Convert：纯映射
UserVO vo = sysUserConvert.toVO(user);
```

## 五、异常体系

### 5.1 分层

| 层级 | 职责 | 示例 |
|------|------|------|
| **全局基类** | `BusinessException` + `ErrorCode` 接口，统一被 `GlobalExceptionHandler` 捕获 | `common/exception/` |
| **模块根异常** | 各模块自建 `XxxException extends BusinessException` | `modules/game/exception/GameException.java` |
| **模块枚举** | 各模块自建 `XxxErrorCode` 枚举，实现 `ErrorCode` | `modules/game/exception/GameErrorCode.java` |

- 统一的是**全局处理入口**（`GlobalExceptionHandler` 捕获 `BusinessException`），不是异常类本身。
- **每个模块必须有自己独立的异常类层次**：根异常 + 若干子异常 + 错误码枚举，禁止直接 `new BusinessException(...)`。

### 5.2 错误码语义

- 语义对齐 HTTP 状态码（400/401/403/404/409/500），前端据此做全局处理。
- 错误消息支持 `String.format` 占位符。

```java
// game 模块：当前统一使用模块根异常 + 错误码枚举
throw new GameException(GameErrorCode.SAVE_VERSION_CONFLICT);
throw new GameException(GameErrorCode.RAID_IN_PROGRESS);
throw new GameException(GameErrorCode.CONFIG_NOT_FOUND);

// 可按模块维度统一捕获
catch (GameException e) { ... }
// 后续领域细分时可扩展子异常（如 GameSaveException extends GameException）再精确捕获
```

## 六、常量与枚举

- **禁止魔法字符串/魔法数字**。
- 离散值/状态/类型/动作/错误码等**尽量使用枚举**（`enums/` 包），枚举携带稳定的 wire value（字符串/整数）并集中处理序列化/反序列化。
- 模块级非枚举常量放 `constant/XxxConstants.java`：`public final class` + `private` 构造器；JSON 字段名、默认值、阈值等集中定义。
- WebSocket 帧类型按模块拆分：通用类型在 `common/infra/ws/WsTypeConstants`，业务类型在 `modules/{module}/websocket/XxxTypeConstants`（优先枚举化）。
- 新增协议字段/枚举 wire value 时前后端同步更新并覆盖契约测试。

## 七、用户标识约定

- **客户端使用 `userCode`（UUID 字符串）**作为用户唯一标识。
- **数据库主键 `Long id`（含 `userId`）不暴露给客户端**，仅用于内部关联、数据库查询。
- 所有对外标识统一使用 `*Code` 命名：`userCode`、`roomCode`、`raidCode`、`entityCode`、`mapTemplateCode`、`targetCode`、`extractPointCode`、`itemInstanceCode`、`containerCode`、`eventCode` 等；协议帧/DTO/VO 中禁止出现内部 `id`。
- Controller/VO 中对外暴露 `code`/`*Code`，内部 Service/Repository 使用 `id`；Entity 与对外 DTO/VO 通过 MapStruct/协议转换层隔离。

## 八、WebSocket 规范

- 通用 WS 基础设施下沉到 `common/infra/ws/`（`WsEnvelope`、`WebSocketSessionManager`、`WsHandshakeInterceptor`、`WsTypeConstants` 等）。
- 模块级 Handler 仅做帧路由，业务逻辑委托给 Service。
- JSON 字段名、默认值、前缀等**全部提取为常量**，禁止硬编码字符串。

## 九、数据库与 SQL 规范（PostgreSQL）

- **数据库统一 PostgreSQL 15/16**，禁止引入 SQLite/MySQL 方言依赖或 profile。
- **schema 变更走 Flyway**：在 `backend/src/main/resources/db/migration/` 下新增 `V{n}__说明.sql`，禁止手工改库或修改已发布的 V1 脚本；实体字段变更必须同步新增迁移脚本。
- **JSON 字段**：数据库使用 `JSONB`；实体字段使用 `String`，并配置：
  - 类上 `@TableName(value = "表名", autoResultMap = true)`
  - 字段上 `@TableField(typeHandler = JsonbTypeHandler.class)`
  - `JsonbTypeHandler` 位于 `common/mybatis/JsonbTypeHandler.java`
- **继承 `BaseEntity` 的实体表必须包含完整基础列**：`create_by`、`create_time`、`update_by`、`update_time`、`deleted`、`version`；若表不使用某列，应显式调整实体而非让映射悬空。
- 时间字段：`TIMESTAMP(3)` 对应 `LocalDateTime`；标识符全部小写下划线，不加双引号/反引号；主键 `BIGINT` + 应用侧 `ASSIGN_ID` 雪花 ID。
- 分页方言由 `mybatis-plus.pagination.db-type` 配置，默认 `POSTGRE_SQL`。
- 自定义 SQL 允许 PostgreSQL 原生语法（如 JSONB 查询 `->>` / `@>`、`ON CONFLICT`），但仅限复杂场景，常规 CRUD 仍使用 `Wrappers.lambdaQuery()`。
- 查询/写入后注意逻辑删除（`@TableLogic`）与乐观锁（`@Version`）语义；表结构变更后需在本地 PostgreSQL 上实际执行 Flyway + 接口冒烟。

## 十、通用约定

- 统一返回 `Result<T>`，`Result.success(data)` / `Result.error(code, message)`。
- 乐观锁：`BaseEntity` 已含 `@Version Integer version`，业务层无需手动处理版本号。
- 逻辑删除：`BaseEntity` 已含 `@TableLogic Integer deleted`。
- 依赖注入统一使用 `@RequiredArgsConstructor`（Lombok），禁止字段 `@Autowired`。
- 日志使用 `@Slf4j`。
- 类注释说明职责，复杂逻辑加行注释说明意图。
- 模块依赖使用 Spring Boot 4 对应 starter：`spring-boot-starter-aspectj`、`mybatis-plus-spring-boot4-starter`、`sa-token-spring-boot4-starter`、`druid-spring-boot-4-starter`；不要混入 Boot 2/3 的旧 starter。
- 新代码使用 Jakarta 命名空间（`jakarta.validation.*`、`jakarta.servlet.*`）和 Jackson 3（`tools.jackson.databind.*`），禁止再引入 `javax.validation` / `javax.servlet`。
- 如使用新语言特性，可直接使用 JDK 25（records、switch 表达式、文本块、虚拟线程等）；注意项目编译与运行统一使用 JDK 25。

## 十一、目录结构模板

```
modules/{module}/
  controller/
  service/
    impl/
  repository/
  mapper/
  entity/
  dto/
  vo/
  convert/
  domain/            # 领域模型与装配器
  constant/
  enums/
  exception/
  websocket/
```

## 十二、典型反例（已修正）

| 反例 | 正确做法 |
|------|---------|
| Mapper 中写 `@Select` 做常规查询 | Repository 中用 `Wrappers.lambdaQuery()` |
| Controller 中定义内部类 DTO | 提取到 `dto/` 包 |
| 魔法字符串 `"type"`、`"data"`、`"factory"` | 提取到常量类 |
| 对外暴露 `userId` | 对外暴露 `userCode`，内部用 `userId` |
| ServiceImpl 直接注入 Mapper | 注入 Repository |
| 多个 Repository 重复 `save`/`findById` | 提取 `BaseRepository` 基类 |
| VO 中手写 `static from()` 方法 | 使用 MapStruct `@Mapper` 接口 |
| 手动逐字段 `setXxx()` 做 Entity→VO 转换 | 使用 MapStruct 自动生成映射 |
| 在 Entity 中写 enable/disable/remove 等领域方法 | 领域行为放 `domain/` 领域模型，Entity 只映射字段 |
| 使用 `javax.validation` / `javax.servlet` | 使用 `jakarta.validation` / `jakarta.servlet` |
| JSON 字段用 `TEXT` / 手写 PGobject 转换 | PostgreSQL `JSONB` + `JsonbTypeHandler` + `autoResultMap = true` |
| 手工执行建表 SQL 或修改历史迁移脚本 | 新增 Flyway `V{n}__xxx.sql` 版本脚本 |
