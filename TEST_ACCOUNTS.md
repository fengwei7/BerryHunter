# 测试账号文档

## 账号列表

| 账号 | 密码 | 昵称 | 角色 | 权限说明 |
|------|------|------|------|----------|
| `admin` | `admin123` | 管理员 | admin | 全部权限（用户/角色/权限/文件/导出） |
| `operator` | `operator123` | 运营人员 | operator | 用户查看、文件管理、数据导出 |
| `viewer` | `viewer123` | 观察员 | viewer | 只读查看（用户/角色/权限/文件列表） |
| `user1` | `user123` | 测试用户 | user | 仅可访问个人中心，无管理权限 |

## 角色权限矩阵

### admin（超级管理员）

拥有系统全部 15 项有效权限：

| 模块 | 权限 |
|------|------|
| 用户管理 | `user:view` `user:create` `user:update` `user:delete` `user:assign` |
| 角色管理 | `role:view` `role:create` `role:update` `role:delete` |
| 权限管理 | `permission:view` `permission:create` `permission:update` `permission:delete` |
| 运营功能 | `file:view` `file:delete` `export:execute` |

### operator（运营人员）

负责日常运营与数据运维，无系统配置权限：

| 模块 | 权限 |
|------|------|
| 用户管理 | `user:view` |
| 运营功能 | `file:view` `file:delete` `export:execute` |

### viewer（只读观察员）

仅可查看各类数据，无任何修改/操作权限：

| 模块 | 权限 |
|------|------|
| 用户管理 | `user:view` |
| 角色管理 | `role:view` |
| 权限管理 | `permission:view` |
| 运营功能 | `file:view` |

### user（普通用户）

无管理权限，仅可访问与个人相关的功能（聊天、个人中心等）。

## 系统权限清单

当前系统共定义 **15** 项权限：

```
user:view      user:create      user:update      user:delete      user:assign
role:view      role:create      role:update      role:delete
permission:view  permission:create  permission:update  permission:delete
file:view      file:delete
export:execute
```

> 注：
> - `job:view`、`job:trigger` 已随定时任务模块移除而清理。
> - `online:view` 已移除，在线状态改为群聊级接口（`GET /chat/conversation/{code}/online`），群成员自然可见。

## 数据库维护说明

1. 角色与权限数据已持久化入库，随应用启动保留。
2. 测试账号（admin/operator/viewer/user1）已写入数据库，可直接登录验证。
3. 密码采用 BCrypt 加密存储，明文密码仅用于登录输入。
