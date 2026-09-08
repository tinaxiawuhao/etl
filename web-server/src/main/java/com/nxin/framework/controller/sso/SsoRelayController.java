package com.nxin.framework.controller.sso;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * ETL 集成单点登录 relay（MateClaw 场景）。
 *
 * <p>MateClaw 以服务账号登录本系统后，把 Sa-Token 令牌拼到
 * {@code GET /api/sso-relay?token=..&next=..}（经前端 nginx 的 /api 代理到达本端点，
 * 因此与 nxin UI 同源）。本端点：
 * <ol>
 *   <li>通过本机回环调用 {@code GET /me}（携带该令牌）校验令牌有效性；</li>
 *   <li>有效 → 返回一段极小的 HTML：把令牌写入浏览器 localStorage（nxin UI 的
 *       {@code pinia-plugin-persistedstate} key：{@code <namespace>-core-access}），
 *       然后跳转 {@code next} 指向的站内页 —— UI 整页加载时从 localStorage 恢复登录态，
 *       不再出现 nxin 登录页；</li>
 *   <li>无效/缺失 → 302 到 nxin 自己的登录页（nxin 独立部署、或令牌非法时，
 *       用户照常走登录流程，功能不受影响）。</li>
 * </ol>
 */
@Slf4j
@RestController
public class SsoRelayController {

    /** 兜底 localStorage key：当页面上还没有任何 nxin UI 写过的 -core-access key 时使用。
     *  正常情况 UI 初始化后即有，会优先被遍历命中，此处仅保证极冷启动可用。 */
    private static final String FALLBACK_STORE_KEY = "vben-web-ele-5.5.2-prod-core-access";

    @Value("${server.port:8000}")
    private int serverPort;

    @Autowired
    private ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @GetMapping("/sso-relay")
    public ResponseEntity<String> relay(
            @RequestParam(value = "token", required = false) String token,
            @RequestParam(value = "next", required = false) String next,
            HttpServletResponse response) throws IOException {
        boolean valid = StringUtils.hasText(token) && tokenValid(token.trim());
        if (!valid) {
            // 令牌缺失/无效：nxin 独立部署时用户照常登录
            log.info("[SSO-relay] 令牌无效或缺失，跳转登录页（length={}）",
                    token == null ? 0 : token.length());
            response.sendRedirect("/auth/login");
            return null;
        }
        String target = sanitizeNext(next);
        log.info("[SSO-relay] 校验通过，注入 UI 会话后跳转 {}", target);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(buildHtml(token.trim(), target));
    }

    /** 回环调用本服务受保护端点 /me 校验令牌（Sa-Token 由拦截器校验）。 */
    private boolean tokenValid(String bearerToken) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://127.0.0.1:" + serverPort + "/me"))
                    .header("Authorization", "Bearer " + bearerToken)
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return resp.statusCode() >= 200 && resp.statusCode() < 300;
        } catch (Exception e) {
            log.warn("[SSO-relay] 令牌校验失败：{}", e.toString());
            return false;
        }
    }

    /** 仅允许站内相对路径，防止 open-redirect。 */
    private static String sanitizeNext(String next) {
        if (next == null) {
            return "/";
        }
        String t = next.trim();
        if (!t.startsWith("/") || t.startsWith("//")) {
            return "/";
        }
        if (t.indexOf('\\') >= 0 || t.indexOf('<') >= 0 || t.indexOf('>') >= 0
                || t.indexOf('"') >= 0 || t.indexOf('\'') >= 0 || t.indexOf('\n') >= 0) {
            return "/";
        }
        return t;
    }

    private String buildHtml(String token, String target) throws IOException {
        // 用 ObjectMapper 生成合法 JSON 字符串字面量，安全嵌入 <script>（转义引号/反斜杠等）
        String tokenLiteral = objectMapper.writeValueAsString(token);
        String targetLiteral = objectMapper.writeValueAsString(target);
        String fallbackKeyLiteral = objectMapper.writeValueAsString(FALLBACK_STORE_KEY);
        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<title>正在进入弈擎智能…</title></head><body><script>\n"
                + "(function () {\n"
                + "  var T = " + tokenLiteral + ";\n"
                + "  var fallbackKey = " + fallbackKeyLiteral + ";\n"
                + "  var next = " + targetLiteral + ";\n"
                + "  try {\n"
                + "    function seed(key) {\n"
                + "      var cur = null;\n"
                + "      try { cur = JSON.parse(localStorage.getItem(key) || 'null'); } catch (e) {}\n"
                + "      var obj = (cur && typeof cur === 'object') ? cur : {};\n"
                + "      obj.accessToken = T;\n"
                + "      if (!('refreshToken' in obj)) obj.refreshToken = null;\n"
                + "      if (!('accessCodes' in obj)) obj.accessCodes = [];\n"
                + "      localStorage.setItem(key, JSON.stringify(obj));\n"
                + "    }\n"
                + "    var found = false;\n"
                + "    for (var i = 0; i < localStorage.length; i++) {\n"
                + "      var k = localStorage.key(i);\n"
                + "      if (k && k.indexOf('-core-access') > 0) { seed(k); found = true; }\n"
                + "    }\n"
                + "    if (!found) seed(fallbackKey);\n"
                + "  } catch (e) {}\n"
                + "  location.replace(next);\n"
                + "})();\n"
                + "</script></body></html>";
    }
}
