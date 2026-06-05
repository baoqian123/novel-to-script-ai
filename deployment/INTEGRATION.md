# 集成到 RuoYi-AI

将本模块挂载到 RuoYi-AI 3.0.0 项目，三步完成。

## 1. 拷贝后端模块

```bash
cp -r backend/ruoyi-novel-script/ ruoyi-ai/ruoyi-modules/ruoyi-novel-script/
```

修改 `ruoyi-ai/ruoyi-modules/pom.xml`，在 `<modules>` 中添加：

```xml
<module>ruoyi-novel-script</module>
```

修改 `ruoyi-ai/ruoyi-admin/pom.xml`，在 `<dependencies>` 中添加：

```xml
<dependency>
    <groupId>org.ruoyi</groupId>
    <artifactId>ruoyi-novel-script</artifactId>
</dependency>
```

## 2. 配置数据库

执行 `docs/novel-script-schema.sql` 建表。

## 3. 放行 API 认证

修改 `ruoyi-ai/ruoyi-admin/src/main/resources/application.yml`，在 `security.excludes` 中添加：

```yaml
- /api/novel-script/**
```

## 4. 启动

```bash
cd ruoyi-ai
mvn install -DskipTests
mvn spring-boot:run -pl ruoyi-admin
```

前端：

```bash
cd frontend/ruoyi-novel-script-ui
npm install && npm run dev
```
