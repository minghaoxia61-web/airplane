# 实验五 Java 服务端

## 启动

在 `server` 目录运行：

```powershell
.\run-server.ps1
```

默认端口：

- TCP 联机对战：`8888`
- HTTP 云排行榜：`8080`

Android 模拟器访问宿主机地址：`10.0.2.2`。

真机联机时，手机与电脑需要在同一局域网，填写电脑的 `ipconfig` IPv4 地址，并放行防火墙的 8888、8080 端口。

## 云排行榜接口

上传成绩：

```http
POST /api/ranks
Content-Type: application/json

{"name":"玩家A","score":980}
```

查询排行榜：

```http
GET /api/ranks
```

返回示例：

```json
[{"name":"玩家A","score":980},{"name":"玩家B","score":850}]
```
## 端口被占用时

```powershell
.\run-server.ps1 --battle-port 18888 --http-port 18080
```

Android 客户端中填写对应的联机端口和 HTTP 端口即可。