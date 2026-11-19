# SQL 脚本说明

本目录只有**新增表**的建表脚本，原有表（user / book / bookcopy / loan / bookrecommend）
继续使用作业二提供的 `librarydb` 数据库，不做结构修改。

| 文件 | 说明 |
| --- | --- |
| `schema-springboot2026.sql` | 新增 5 张表：attachment、reservation、notification、operationlog、user_token |

## 使用方式

1. **推荐**：项目启动时自动执行（`src/main/resources/schema.sql`，`spring.sql.init.mode=always`），
   使用 `CREATE TABLE IF NOT EXISTS`，可重复执行，无需手工建表。
2. 手动执行：

```bash
mysql -uroot -p123456 --default-character-set=utf8mb4 librarydb < sql/schema-springboot2026.sql
```

> 注意：如果数据库中已经存在旧版 `user_token` 表（缺少 `createTime/updateTime` 列），
> 请先 `DROP TABLE user_token;` 再执行脚本，或手动补列：
>
> ```sql
> ALTER TABLE user_token ADD COLUMN createTime DATETIME(3) NULL,
>                        ADD COLUMN updateTime DATETIME(3) NULL;
> ```

## 演示数据

为展示封面、相关图片、预约推送等功能，当前数据库额外包含 3 本演示图书、借阅记录、预约、
消息、推荐和操作日志。若需恢复老师提供的原始数据，还原作业二的数据库备份后重启项目即可，
新表会自动创建，不会带入演示数据。