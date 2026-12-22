# Berry Backend 编码规范（Agent 参考）

## 一、技术栈

- Java 8 (Zulu)
- Spring Boot 2.7.18
- MyBatis-Plus 3.5.3.2
- Sa-Token 1.40.0
- 数据库：SQLite（开发）/ MySQL（生产）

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
| **Entity** | 数据库实体 | `entity/` | 只映射表字段，不加业务逻辑 |
| **DTO** | 接口入参 | `dto/` | 用于 `@RequestBody`，可配 `@Valid` |
| **VO** | 接口出参 | `vo/` | 扁平化、按需组装，不暴露内部 ID |
| **Convert** | Entity → VO / DTO 转换 | `convert/` | MapStruct `@Mapper(componentModel = "spring")` |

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

1. **Service 层**：批量预取所有关联数据（users、files、conversations 等），组装成 Map。
2. **MapStruct Mapper**：只做纯字段映射；如需外部数据，通过参数传入，不在 Mapper 中直接调 Repository。

```java
// Service：预取数据
Map<Long, SysUser> users = sysUserRepository.findByIds(userIds).stream()...

// Convert：纯映射
MemberVO vo = chatCommonMapper.toMemberVO(member, users.get(member.getUserId()));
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
// game 模块：按领域抛对应子异常
throw new GameSaveException(GameErrorCode.SAVE_VERSION_CONFLICT);
throw new GameRaidException(GameErrorCode.RAID_IN_PROGRESS);
throw new GameConfigException(GameErrorCode.CONFIG_NOT_FOUND);

// 可按模块维度统一捕获
catch (GameException e) { ... }
// 或按子领域精确捕获
catch (GameSaveException e) { ... }
```

## 六、常量与枚举

- **禁止魔法字符串**。
- 模块级非枚举常量放 `constant/XxxConstants.java`：`public final class` + `private` 构造器。
- 类型/状态/角色等离散值语义放 `enums/` 包内枚举。
- WebSocket 帧类型按模块拆分：通用类型在 `common/infra/ws/WsTypeConstants`，业务类型在 `modules/{module}/websocket/XxxTypeConstants`。

## 七、用户标识约定

- **客户端使用 `userCode`（UUID 字符串）**作为用户唯一标识。
- **`userId`（Long）不暴露给客户端**，仅用于内部关联、数据库查询。
- Controller/VO 中对外暴露 `code`，内部 Service/Repository 使用 `id`。

## 八、WebSocket 规范

- 通用 WS 基础设施下沉到 `common/infra/ws/`（`WsEnvelope`、`WebSocketSessionManager`、`WsHandshakeInterceptor`、`WsTypeConstants` 等）。
- 模块级 Handler 仅做帧路由，业务逻辑委托给 Service。
- JSON 字段名、默认值、前缀等**全部提取为常量**，禁止硬编码字符串。

## 九、通用约定

- 统一返回 `Result<T>`，`Result.success(data)` / `Result.error(code, message)`。
- 乐观锁：`BaseEntity` 已含 `@Version Integer version`，业务层无需手动处理版本号。
- 逻辑删除：`BaseEntity` 已含 `@TableLogic Integer deleted`。
- 依赖注入统一使用 `@RequiredArgsConstructor`（Lombok），禁止字段 `@Autowired`。
- 日志使用 `@Slf4j`。
- 类注释说明职责，复杂逻辑加行注释说明意图。

## 十、目录结构模板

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
  constant/
  enums/
  exception/
  websocket/
```

## 十一、典型反例（已修正）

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
