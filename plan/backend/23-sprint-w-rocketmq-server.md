# 在自有服务器上部署 RocketMQ（Sprint W）

> 面向：你现在的 Ubuntu（示例 IP `192.168.5.16`，以你机器为准）。  
> 方式：**Docker Compose**（简单、好卸、和本机指南一致）。  
> App（Windows 开发机或以后同机部署）只改 `name-server`，**代码不用分叉**。

配套：[23-sprint-w-code-guide.md](./23-sprint-w-code-guide.md) · [23-sprint-w-async-mq.md](./23-sprint-w-async-mq.md)

---

## 0. 你要达成的结果

```text
Ubuntu 服务器
  ├── NameServer  :9876
  └── Broker      :10911（对外宣告 IP = 服务器局域网/内网 IP）

Windows 上的 TaskForge
  └── taskforge.rocketmq.name-server: 192.168.5.16:9876
```

先确认：开发机能 `ping` / `Test-NetConnection` 到该服务器的 **9876、10911**。

```powershell
# 在 Windows 上测（装好后再测一次）
Test-NetConnection 192.168.5.16 -Port 9876
Test-NetConnection 192.168.5.16 -Port 10911
```

---

## 1. 服务器准备

SSH 登录 Ubuntu 后执行：

```bash
# 已有 Docker 可跳过
sudo apt update
sudo apt install -y docker.io docker-compose-v2
# 若只有旧包名：
# sudo apt install -y docker.io docker-compose

sudo usermod -aG docker $USER
# 重新登录 SSH 一次，让 docker 组生效
docker version
```

内存建议：**≥ 2GB 可用**（Broker 默认 JVM 偏大时，下面 compose 已压到较小堆）。

建目录（路径可改）：

```bash
mkdir -p ~/rocketmq/{data/namesrv,data/broker,logs,conf}
cd ~/rocketmq
```

---

## 2. 写 Broker 配置（最关键）

`brokerIP1` **必须是开发机/App 能访问的 IP**，不要写 `127.0.0.1`，也不要只写 Docker 内部网段。

```bash
# 把 192.168.5.16 换成你的服务器 IP
cat > ~/rocketmq/conf/broker.conf <<'EOF'
brokerClusterName = DefaultCluster
brokerName = broker-a
brokerId = 0
deleteWhen = 04
fileReservedTime = 48
brokerRole = ASYNC_MASTER
flushDiskType = ASYNC_FLUSH
# ★ 改成你的服务器 IP（局域网或云内网）
brokerIP1 = 192.168.5.16
autoCreateTopicEnable = true
EOF
```

> 云主机若只有内网 IP 给 App 用，就填内网 IP；若 App 走公网，填公网 IP，并在安全组放行端口（**生产更推荐同内网，不要对公网裸奔**）。

---

## 3. docker-compose.yml

```bash
cat > ~/rocketmq/docker-compose.yml <<'EOF'
services:
  namesrv:
    image: apache/rocketmq:5.1.4
    container_name: tf-rmq-namesrv
    ports:
      - "9876:9876"
    environment:
      JAVA_OPT_EXT: "-Xms256m -Xmx256m"
    volumes:
      - ./data/namesrv:/home/rocketmq/logs
    command: sh mqnamesrv
    restart: unless-stopped

  broker:
    image: apache/rocketmq:5.1.4
    container_name: tf-rmq-broker
    ports:
      - "10911:10911"
      - "10909:10909"
    environment:
      NAMESRV_ADDR: "namesrv:9876"
      JAVA_OPT_EXT: "-Xms512m -Xmx512m"
    volumes:
      - ./data/broker:/home/rocketmq/store
      - ./logs:/home/rocketmq/logs
      - ./conf/broker.conf:/home/rocketmq/rocketmq-5.1.4/conf/broker.conf
    depends_on:
      - namesrv
    command: sh mqbroker -n namesrv:9876 -c /home/rocketmq/rocketmq-5.1.4/conf/broker.conf
    restart: unless-stopped
EOF
```

> 若镜像里 conf 路径因版本不同报错，进容器 `ls /home/rocketmq` 看实际目录，改 `-c` 与 volumes 右侧路径。  
> 拉不动官方镜像时，可换国内镜像源或先 `docker pull` 能用的 `apache/rocketmq` 标签。

启动：

```bash
cd ~/rocketmq
docker compose up -d
# 旧版命令：docker-compose up -d

docker ps
docker logs tf-rmq-namesrv --tail 50
docker logs tf-rmq-broker --tail 50
```

Broker 日志里应能看到注册到 NameServer、`brokerIP1=你的IP`。

---

## 4. 防火墙 / 安全组

Ubuntu ufw（若启用）：

```bash
sudo ufw allow 9876/tcp
sudo ufw allow 10911/tcp
sudo ufw allow 10909/tcp
sudo ufw status
```

云厂商控制台：给这台机器入站放行 **9876、10911、10909**（来源尽量限开发机/应用网段）。

---

## 5. 创建 Topic

应用里默认 Topic 名：`TF_SITE_MESSAGE`（与 code-guide 一致）。

```bash
docker exec -it tf-rmq-broker sh -c './mqadmin updateTopic -n namesrv:9876 -t TF_SITE_MESSAGE -c DefaultCluster'
```

若提示找不到 `mqadmin`，试：

```bash
docker exec -it tf-rmq-broker bash
# 容器内
find / -name mqadmin 2>/dev/null
# 或
sh mqadmin updateTopic -n namesrv:9876 -t TF_SITE_MESSAGE -c DefaultCluster
```

开启了 `autoCreateTopicEnable=true` 时，第一次发送也可能自动建 Topic；**正式环境仍建议显式创建**。

查看集群：

```bash
docker exec -it tf-rmq-broker sh -c './mqadmin clusterList -n namesrv:9876'
```

---

## 6. 开发机连这台 MQ

1. 复制并编辑本地配置（勿提交）：

`taskforge-admin/src/main/resources/application-local.yml`

```yaml
taskforge:
  rocketmq:
    enabled: true
    name-server: 192.168.5.16:9876   # 改成你的服务器 IP
    producer-group: tf_site_producer
    consumer-group: tf_site_consumer
    topic: TF_SITE_MESSAGE
    tag: site_message
    stale-seconds: 30
```

2. 同步改 `application-local.yml.example` 里加一段**占位**注释（不要写真实生产地址进仓库也行，只写示例 IP）。

3. Windows 再测端口：

```powershell
Test-NetConnection 192.168.5.16 -Port 9876
Test-NetConnection 192.168.5.16 -Port 10911
```

两边都 `TcpTestSucceeded : True` 再启 TaskForge。

---

## 7. 常见翻车点

| 现象 | 原因 | 处理 |
|------|------|------|
| NameServer 通，发送超时 | `brokerIP1` 写成 127.0.0.1 / 容器 IP | 改成宿主机可达 IP，重启 broker |
| 连不上 9876 | 防火墙 / 安全组 / Docker 没映射 | 查 `docker ps` 端口、`ufw`、云安全组 |
| 内存被杀 | 小机器默认堆太大 | 保持 compose 里较小的 `JAVA_OPT_EXT` |
| 镜像 pull 失败 | 网络 | 配 Docker 镜像加速或换可拉取的 tag |
| 本机曾起过同名容器 | 端口占用 | `docker rm -f tf-rmq-namesrv tf-rmq-broker` 再 up |

---

## 8. 日常命令

```bash
cd ~/rocketmq
docker compose ps
docker compose logs -f broker
docker compose restart
docker compose down          # 停掉（数据在 ./data，一般还在）
docker compose down -v       # 慎用：可能清卷（本 compose 用的是绑定目录）
```

---

## 9. 和「上云」的关系

- 现在：MQ 放在你这台 Ubuntu，Windows 跑 App 联调 W。  
- 以后：App 也部署到同一台或同 VPC 另一台，`name-server` 改成 **内网 IP:9876** 即可。  
- 生产加固（以后再做）：独立用户、限制来源 IP、监控磁盘、关闭公网暴露、考虑主从——**本 Sprint 不要求**。

---

## 10. 验收清单（装完打勾）

- [ ] `docker ps` 里 namesrv、broker 为 Up  
- [ ] `clusterList` 能看到 broker  
- [ ] Windows `Test-NetConnection` 9876/10911 成功  
- [ ] Topic `TF_SITE_MESSAGE` 已创建（或确认可自动创建）  
- [ ] `application-local.yml` 已指向该 NameServer，且未提交 git  

装完后按 code-guide 从 **W0 依赖 / 建表** 继续写代码；MQ 环境算 W0 的服务器版完成。
