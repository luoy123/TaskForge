# Sprint V 完整代码指南（WebSocket 在线推送）

> 配套计划：[22-sprint-v-websocket.md](./22-sprint-v-websocket.md)  
> 前端对齐：[../frontend/18-sprint-websocket.md](../frontend/18-sprint-websocket.md)  
> 用法：按 V0 → V1 → V2 → V3 顺序敲；前端 F18 可并行看文末。  
> 对照只读：`E:\pmhub-boot` 的 `framework/websocket/*`（**javax** + 按 sessionId 存人）。  
> **不做**：多实例 Redis pub/sub、集群广播；本 Sprint **单机**。

---

## 先看清楚的几件事（写之前必读）

| 现状 | 影响 | 本指南处理 |
|------|------|------------|
| pmhub 用 `javax.websocket` | Boot3 是 **jakarta** | import 全改 `jakarta.websocket.*` |
| pmhub `WebSocketUsers` 的 key 是 **sessionId** | 无法按 userId 定点推送 | key 改为 **`Long userId`**；同用户新连接 **覆盖并关闭旧 Session** |
| pmhub Security 对 `/websocket/**` **permitAll**，握手不验 JWT | 计划要求握手带 token | 仍 permitAll（升级握手别被 JWT 过滤器拦死），**在 `@OnOpen` 里验 query `token`**，失败 `session.close()` |
| `@ServerEndpoint` 不是 Spring 管的普通 Bean | `@Autowired` 常为 null | 用 `WebSocketSpringConfigurator` + `ApplicationContext` 取 `TokenService` |
| U 的 `DbMessageSender` 在 `taskforge-oa` | oa 不该直接依赖 framework 实现细节（可选） | **推荐**：`common` 里放接口 `RealtimeMessagePush`，framework 实现，oa 只调接口 |
| Vite 默认代理不升级 WS | 前端连不上 | `vite.config.js` 给 `/dev-api` 加 `ws: true` |
| `onlineCount` vs J2 Redis 在线用户 | 易混 | 接口注释写清：这是 **WebSocket 连接数** |

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run "-Dspring-boot.run.profiles=dev"
```

最终文件清单（✚ 新建，✎ 修改）：

```text
taskforge-common
  ✚ websocket/RealtimeMessagePush.java      # 推送接口（解耦 oa ↔ framework）

taskforge-framework
  ✎ pom.xml                                 # spring-boot-starter-websocket
  ✚ websocket/WebSocketConfig.java
  ✚ websocket/WebSocketUsers.java           # ConcurrentHashMap<Long, Session>
  ✚ websocket/WebSocketServer.java          # /websocket/message
  ✚ websocket/WebSocketSpringConfigurator.java
  ✚ websocket/RealtimeMessagePushImpl.java
  ✚ websocket/SemaphoreUtils.java           # 可选：连接数上限
  ✎ web/service/TokenService.java           # getLoginUserByJwt(String)
  ✎ config/SecurityConfig.java              # /websocket/** permitAll

taskforge-oa
  ✎ service/impl/DbMessageSender.java       # insert 成功后 push JSON
  （WxMessageSender 只调 Db，不必再推一次）

taskforge-admin
  ✎ controller/oa/SiteMessageController.java  # onlineCount、可选 pushTest

taskforge-ui（F18）
  ✚ utils/websocket.js
  ✎ layout/index.vue
  ✎ vite.config.js                          # ws: true
```

---

## V0 依赖 + Security + Token 按字符串解析

### 0.1 `taskforge-framework/pom.xml`

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-websocket</artifactId>
</dependency>
```

Boot 会带上 Tomcat 的 jakarta WebSocket 实现。

### 0.2 SecurityConfig

WebSocket 握手走 HTTP Upgrade。若仍走 JWT Filter 且无 Authorization 头，会被拦。  
**做法**：路径放行，鉴权放到 `@OnOpen`（对照 pmhub 放行 `/websocket/**`，但我们多一步验 token）。

```java
// SecurityConfig permitAll 列表追加：
"/websocket/**"
```

### 0.3 TokenService 增加「纯 JWT 字符串」解析

握手时没有 `HttpServletRequest` 业务封装，只有 query：

```
ws://host/websocket/message?token=<登录返回的 JWT>
```

在 `TokenService` 追加（逻辑与 `getLoginUser(request)` 相同，只是 token 直接传入）：

```java
/**
 * WebSocket 握手用：从 JWT 字符串还原 LoginUser（走 Redis）。
 * @return 无效或过期返回 null
 */
public LoginUser getLoginUserByJwt(String jwtToken) {
    if (StringUtils.isEmpty(jwtToken)) {
        return null;
    }
    // 若前端误带 "Bearer "，剥掉
    if (jwtToken.startsWith(Constants.TOKEN_PREFIX)) {
        jwtToken = jwtToken.substring(Constants.TOKEN_PREFIX.length()).trim();
    }
    try {
        JWT jwt = JWTUtil.parseToken(jwtToken).setSigner(getSigner());
        if (!jwt.verify()) {
            return null;
        }
        String uuid = (String) jwt.getPayload("uuid");
        return redisCache.getCacheObject(getTokenKey(uuid));
    } catch (Exception e) {
        return null;
    }
}
```

> `getTokenKey` 若是 private，本方法放在同类即可；不要把 secret 暴露到 oa。

### 验证 V0

编译过；浏览器直接打开 `ws://localhost:1234/websocket/message`（无实现时可能 404，有实现后进 V1）。

---

## V1 端点 + 按 userId 会话表 + 握手鉴权

### 1.1 公共推送接口（解耦）

```java
// taskforge-common/.../websocket/RealtimeMessagePush.java
package com.zhq.taskforge.common.websocket;

/**
 * 站内实时推送。framework 用 WebSocket 实现；没连上就静默跳过。
 */
public interface RealtimeMessagePush {

    /**
     * @param userId 接收人
     * @param json   已序列化好的文本（前端按 JSON 解析）
     */
    void push(Long userId, String json);

    /** 当前 WebSocket 连接数（不是 Redis 在线用户） */
    int onlineCount();
}
```

### 1.2 WebSocketUsers（按 userId）

```java
// taskforge-framework/.../websocket/WebSocketUsers.java
package com.zhq.taskforge.framework.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.websocket.Session;

/**
 * 在线 WebSocket 会话。key = userId（对照 pmhub 用 sessionId，这里按计划改掉）。
 */
public final class WebSocketUsers {

    private static final Logger log = LoggerFactory.getLogger(WebSocketUsers.class);

    /** userId → Session */
    private static final Map<Long, Session> USERS = new ConcurrentHashMap<>();

    private WebSocketUsers() {
    }

    /**
     * 登记；若该用户已有连接，关闭旧的再放入新的。
     */
    public static void put(Long userId, Session session) {
        if (userId == null || session == null) {
            return;
        }
        Session old = USERS.put(userId, session);
        if (old != null && old.isOpen() && old != session) {
            try {
                old.close();
            } catch (IOException e) {
                log.warn("关闭旧 WebSocket 失败 userId={}", userId);
            }
        }
    }

    public static void remove(Long userId, Session session) {
        if (userId == null) {
            return;
        }
        // 只移除「仍是自己」的映射，避免误删新连接
        USERS.computeIfPresent(userId, (id, current) -> current == session ? null : current);
    }

    public static int size() {
        return USERS.size();
    }

    /**
     * 定点推送；没有 Session 只打日志，不抛异常。
     */
    public static void sendJson(Long userId, String json) {
        if (userId == null) {
            return;
        }
        Session session = USERS.get(userId);
        if (session == null || !session.isOpen()) {
            log.debug("WebSocket 离线，跳过推送 userId={}", userId);
            return;
        }
        try {
            session.getBasicRemote().sendText(json);
        } catch (IOException e) {
            log.warn("WebSocket 发送失败 userId={}: {}", userId, e.getMessage());
        }
    }
}
```

### 1.3 可选 SemaphoreUtils（连接数上限）

对照 pmhub，单机可先不做；要做就抄：

```java
public final class SemaphoreUtils {
    private SemaphoreUtils() {}

    public static boolean tryAcquire(Semaphore semaphore) {
        try {
            return semaphore.tryAcquire();
        } catch (Exception e) {
            return false;
        }
    }

    public static void release(Semaphore semaphore) {
        try {
            semaphore.release();
        } catch (Exception ignored) {
        }
    }
}
```

### 1.4 Configurator：让 Endpoint 能拿到 Spring Bean

```java
// WebSocketSpringConfigurator.java
package com.zhq.taskforge.framework.websocket;

import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

import jakarta.websocket.server.ServerEndpointConfig;

/**
 * @ServerEndpoint 实例不是 Spring 创建的，用 Configurator 从容器取 Bean。
 */
@Component
public class WebSocketSpringConfigurator extends ServerEndpointConfig.Configurator
        implements ApplicationContextAware {

    private static volatile ApplicationContext context;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        context = applicationContext;
    }

    @Override
    public <T> T getEndpointInstance(Class<T> endpointClass) {
        // 每次新连接一个 Endpoint 实例；依赖从 context 取
        return context.getAutowireCapableBeanFactory().createBean(endpointClass);
    }

    public static <T> T getBean(Class<T> type) {
        return context.getBean(type);
    }
}
```

### 1.5 WebSocketConfig

```java
package com.zhq.taskforge.framework.websocket;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

@Configuration
public class WebSocketConfig {

    /** 扫描 @ServerEndpoint 并注册到容器内嵌 Tomcat */
    @Bean
    public ServerEndpointExporter serverEndpointExporter() {
        return new ServerEndpointExporter();
    }
}
```

### 1.6 WebSocketServer（核心）

```java
package com.zhq.taskforge.framework.websocket;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import com.zhq.taskforge.common.core.domain.model.LoginUser;
import com.zhq.taskforge.framework.web.service.TokenService;

import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

/**
 * 端点：/websocket/message?token=JWT
 * <p>
 * 对照 pmhub WebSocketServer；差异：握手验 JWT、按 userId 入表。
 */
@ServerEndpoint(value = "/websocket/message", configurator = WebSocketSpringConfigurator.class)
public class WebSocketServer {

    private static final Logger log = LoggerFactory.getLogger(WebSocketServer.class);

    /** 本连接绑定的用户；关闭时用来 remove */
    private Long userId;

    @Autowired
    private TokenService tokenService;

    @OnOpen
    public void onOpen(Session session) throws IOException {
        // createBean 后 @Autowired 才有值；若仍 null，兜底：
        if (tokenService == null) {
            tokenService = WebSocketSpringConfigurator.getBean(TokenService.class);
        }

        String token = queryParam(session, "token");
        LoginUser loginUser = tokenService.getLoginUserByJwt(token);
        if (loginUser == null || loginUser.getUserId() == null) {
            log.warn("WebSocket 握手失败：token 无效");
            session.close();
            return;
        }

        this.userId = loginUser.getUserId();
        WebSocketUsers.put(this.userId, session);
        log.info("WebSocket 已连接 userId={}, online={}", this.userId, WebSocketUsers.size());
        // 可选：给前端一个就绪信号（F18 可忽略非 JSON）
        try {
            session.getBasicRemote().sendText("{\"type\":\"connected\"}");
        } catch (IOException ignored) {
        }
    }

    @OnClose
    public void onClose(Session session) {
        if (userId != null) {
            WebSocketUsers.remove(userId, session);
            log.info("WebSocket 断开 userId={}, online={}", userId, WebSocketUsers.size());
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        log.warn("WebSocket 异常 userId={}: {}", userId, error.toString());
        if (userId != null) {
            WebSocketUsers.remove(userId, session);
        }
        try {
            if (session.isOpen()) {
                session.close();
            }
        } catch (IOException ignored) {
        }
    }

    /**
     * 客户端心跳可发 ping；服务端原样或回 pong。业务推送不走这里。
     */
    @OnMessage
    public void onMessage(String message, Session session) {
        if ("ping".equalsIgnoreCase(message)) {
            try {
                session.getBasicRemote().sendText("pong");
            } catch (IOException ignored) {
            }
        }
    }

    private static String queryParam(Session session, String name) {
        Map<String, List<String>> map = session.getRequestParameterMap();
        List<String> values = map.get(name);
        if (values == null || values.isEmpty()) {
            return null;
        }
        return URLDecoder.decode(values.get(0), StandardCharsets.UTF_8);
    }
}
```

> **注意**：类上不要再加 `@Component` 与 `@ServerEndpoint` 叠出两套生命周期时打架；用 Configurator 的 `createBean` 即可。若 `ServerEndpointExporter` 报重复，去掉类上的 `@Component`。

### 1.7 RealtimeMessagePushImpl

```java
package com.zhq.taskforge.framework.websocket;

import org.springframework.stereotype.Component;

import com.zhq.taskforge.common.websocket.RealtimeMessagePush;

@Component
public class RealtimeMessagePushImpl implements RealtimeMessagePush {

    @Override
    public void push(Long userId, String json) {
        WebSocketUsers.sendJson(userId, json);
    }

    @Override
    public int onlineCount() {
        return WebSocketUsers.size();
    }
}
```

### 验证 V1

1. 登录拿 JWT。  
2. 用工具连：`ws://127.0.0.1:1234/websocket/message?token=<JWT>` → 应收到 `connected`。  
3. 去掉 token 或乱填 → 连接立刻断。  
4. 同一账号开两个连接 → 旧的被踢。

---

## V2 接到站内信：insert 后推 JSON

### 2.1 改 `DbMessageSender`

**只在 Db 里推一次**。`WxMessageSender` 已经先调 `dbMessageSender.send(...)`，不要在 Wx 里再 push，否则双消息。

```java
// DbMessageSender 增加
@Autowired(required = false)
private RealtimeMessagePush realtimeMessagePush;

// insert 成功后：
siteMessageMapper.insert(msg);
pushRealtime(msg);

private void pushRealtime(SiteMessage msg) {
    if (realtimeMessagePush == null || msg.getUserId() == null) {
        return;
    }
    // 手写 JSON 或用 fastjson2 / Jackson；字段名与前端约定一致（驼峰）
    String json = String.format(
            "{\"id\":%s,\"title\":%s,\"content\":%s,\"bizType\":%s,\"bizId\":%s,\"readFlag\":%d}",
            jsonStr(msg.getId()),
            jsonStr(msg.getTitle()),
            jsonStr(msg.getContent()),
            jsonStr(msg.getBizType()),
            jsonStr(msg.getBizId()),
            msg.getReadFlag() == null ? 0 : msg.getReadFlag());
    try {
        realtimeMessagePush.push(msg.getUserId(), json);
    } catch (Exception e) {
        // 推送失败绝不拖垮业务事务
        log.warn("实时推送失败 userId={}: {}", msg.getUserId(), e.getMessage());
    }
}

private static String jsonStr(String s) {
    if (s == null) {
        return "null";
    }
    String escaped = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    return "\"" + escaped + "\"";
}
```

更稳妥：用已有 `fastjson2`：

```java
import com.alibaba.fastjson2.JSON;
import java.util.LinkedHashMap;
import java.util.Map;

Map<String, Object> body = new LinkedHashMap<>();
body.put("id", msg.getId());
body.put("title", msg.getTitle());
body.put("content", msg.getContent());
body.put("bizType", msg.getBizType());
body.put("bizId", msg.getBizId());
body.put("readFlag", msg.getReadFlag());
realtimeMessagePush.push(msg.getUserId(), JSON.toJSONString(body));
```

> `taskforge-oa` 若还没有 fastjson2，可加依赖，或继续用手写 `jsonStr`。

### 验证 V2

1. 浏览器 A：admin 登录并连上 WS。  
2. 浏览器 B：另一用户给 admin 指派任务（或直接调会产生站内信的接口）。  
3. A 应立刻收到一条 JSON；B 收不到。  
4. A 关掉页后再发信 → 后端日志「离线跳过」，接口仍 200。

---

## V3 在线连接数 + 可选推测试

### 3.1 SiteMessageController 追加

```java
@Autowired(required = false)
private RealtimeMessagePush realtimeMessagePush;

@Autowired
private MessageSender messageSender; // 已有则复用

/**
 * WebSocket 当前连接数（不是 Redis 在线用户 / J2）。
 */
@GetMapping("/onlineCount")
@Operation(summary = "WebSocket 连接数")
@PreAuthorize("hasAnyAuthority('" + PermissionConstants.OA_MESSAGE_LIST + "', '*:*:*')")
public R<Integer> onlineCount() {
    int n = realtimeMessagePush == null ? 0 : realtimeMessagePush.onlineCount();
    return R.ok(n);
}

/**
 * 管理员给自己推一条（落库 + 实时），方便没业务数据时测 F18。
 */
@PostMapping("/pushTest")
@Operation(summary = "推送测试消息给自己")
@PreAuthorize("hasAnyAuthority('*:*:*')") // 或 hasRole admin / userId==1
public R<Void> pushTest() {
    Long uid = SecurityUtils.getUserId();
    messageSender.send(uid, "WebSocket 测试", "这是一条测试站内信", "ws_test", null);
    return R.ok();
}
```

需要 `import`：`MessageSender`、`RealtimeMessagePush`、`SecurityUtils`、`PostMapping`。

### 验证 V3

- 连上 WS 后 `GET /oa/message/onlineCount` ≥ 1。  
- `POST /oa/message/pushTest` → 本页 WS 收到 JSON，铃铛刷新后也能看到库里的记录。

---

## F18 前端要点（完整代码骨架）

### F18-1 `vite.config.js`

```js
'/dev-api': {
  target: 'http://localhost:1234',
  changeOrigin: true,
  ws: true, // 关键：WebSocket 升级
  rewrite: (path) => path.replace(/^\/dev-api/, ''),
},
```

### F18-2 `utils/websocket.js`

```js
/**
 * 站内 WebSocket：connect / close / 有限次重连。
 * URL: (ws|wss)://{host}{base}/websocket/message?token=JWT
 */

let socket = null
let manualClose = false
let retry = 0
const MAX_RETRY = 5

function buildUrl(token) {
  const base = import.meta.env.VITE_APP_BASE_API || ''
  // 开发：页面 http://localhost:5173，代理前缀 /dev-api
  const proto = location.protocol === 'https:' ? 'wss:' : 'ws:'
  // 走 Vite 代理时用当前 host + base
  const path = `${base}/websocket/message?token=${encodeURIComponent(token)}`
  return `${proto}//${location.host}${path}`
}

/**
 * @param {string} token
 * @param {{ onMessage: (data: any) => void, onOpen?: () => void, onClose?: () => void }} handlers
 */
export function connectWs(token, handlers) {
  if (!token) return
  manualClose = false
  closeWs()

  const url = buildUrl(token)
  socket = new WebSocket(url)

  socket.onopen = () => {
    retry = 0
    handlers.onOpen?.()
  }

  socket.onmessage = (ev) => {
    const raw = ev.data
    if (raw === 'pong') return
    try {
      const data = JSON.parse(raw)
      if (data.type === 'connected') return
      handlers.onMessage?.(data)
    } catch {
      // 非 JSON 忽略
    }
  }

  socket.onclose = () => {
    handlers.onClose?.()
    socket = null
    if (!manualClose && retry < MAX_RETRY) {
      const delay = Math.min(1000 * 2 ** retry, 15000)
      retry += 1
      setTimeout(() => connectWs(token, handlers), delay)
    }
  }

  socket.onerror = () => {
    // onclose 会接着走重连
  }
}

export function closeWs() {
  manualClose = true
  if (socket) {
    try {
      socket.close()
    } catch {
      /* ignore */
    }
    socket = null
  }
}

/** 可选心跳 */
export function startWsHeartbeat(intervalMs = 30000) {
  return setInterval(() => {
    if (socket && socket.readyState === WebSocket.OPEN) {
      socket.send('ping')
    }
  }, intervalMs)
}
```

### F18-3 `layout/index.vue` 接线

```js
import { connectWs, closeWs } from '@/utils/websocket'
import { ElNotification } from 'element-plus'

// onMounted 在已有 token 时：
connectWs(userStore.token, {
  onMessage: (data) => {
    ElNotification({
      title: data.title || '新消息',
      message: data.content || '',
      duration: 4500,
    })
    // 【学员填写】刷新铃铛未读：调用已有 refreshUnread() / MessageDrawer.loadList
    refreshUnread()
  },
})

// onLogout：
closeWs()
userStore.logout()
```

`onUnmounted` 也要 `closeWs()`，避免热更新堆连接。

通知点击跳转可复用 F17 `MessageDrawer` 里的 `navigateByMessage`（抽成 `utils/messageNavigate.js` 更干净，本 Sprint 可先只弹通知 + 刷新未读）。

### 验证 F18

- 登录后控制台 Network → WS 状态 101。  
- pushTest / 指派任务 → `ElNotification` + 未读数增加。  
- 退出后 WS 关闭；无 token 不自动连。

---

## 和 pmhub 的差异（面试/复盘）

| pmhub | TaskForge Sprint V |
|-------|-------------------|
| key = sessionId | key = **userId**，同用户挤掉旧连接 |
| 握手不验登录 | query **token** → `TokenService.getLoginUserByJwt` |
| javax.websocket | **jakarta.websocket** |
| 业务侧几乎靠别的 MQ/企微 | U 的 `DbMessageSender` insert 后 **同步 push** |
| 在线人数信号量 100 | 可选；默认可不限 |

---

## 验收清单（对齐计划）

- [ ] 带 Token 连接成功，无 Token / 坏 Token 拒绝  
- [ ] 给指定用户发一条，仅该用户连接收到  
- [ ] 用户断开后发送不进全局 500（日志即可）  
- [ ] `onlineCount` 返回连接数且注释写清  
- [ ] （F18）登录自动连、退出关闭、有限重连、通知+刷新未读  

写完 V2 建议本地用两个浏览器账号测一遍再提交。
