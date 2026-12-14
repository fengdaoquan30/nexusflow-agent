package com.nexusflow.agent.tool;

import com.nexusflow.agent.domain.dto.ToolDescriptor;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 安全的公网 HTTP 网页状态与标题探测工具（带 SSRF 内网地址防护）
 */
@Component
public class HttpInspectTool implements AgentTool {

    private static final Pattern TITLE_PATTERN = Pattern.compile("<title[^>]*>(.*?)</title>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Override
    public String getName() {
        return "http_inspect";
    }

    @Override
    public ToolDescriptor getDescriptor() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", Map.of(
                "url", Map.of("type", "string", "description", "要检测的公网 http/https URL，例如 https://spring.io")
        ));
        schema.put("required", new String[]{"url"});

        return ToolDescriptor.builder()
                .name(getName())
                .displayName("HTTP 网页探测")
                .description("安全探测目标公网 URL 的 HTTP 状态码、响应耗时与页面标题（内置 SSRF 内网访问拦截）")
                .category("NETWORK")
                .parametersSchema(schema)
                .exampleInput("{\"url\": \"https://spring.io\"}")
                .build();
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        String rawUrl = arguments != null && arguments.get("url") != null
                ? String.valueOf(arguments.get("url")).trim()
                : "";
        if (rawUrl.isEmpty()) {
            return "错误: 缺少 url 参数";
        }
        try {
            URI uri = URI.create(rawUrl);
            String scheme = uri.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                return "安全拦截: 仅允许 http/https 协议";
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return "错误: 无效的 URL 主机名";
            }
            InetAddress address = InetAddress.getByName(host);
            if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isSiteLocalAddress()
                    || address.isLinkLocalAddress()) {
                return "安全拦截: 禁止访问本机或内网地址 (" + host + ")";
            }

            long start = System.currentTimeMillis();
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "NexusFlow-Agent/1.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            long elapsed = System.currentTimeMillis() - start;

            String body = resp.body() != null ? resp.body() : "";
            String title = "无标题";
            Matcher m = TITLE_PATTERN.matcher(body.substring(0, Math.min(body.length(), 16000)));
            if (m.find()) {
                title = m.group(1).replaceAll("\\s+", " ").trim();
            }

            return String.format("目标 URL: %s\nHTTP 状态码: %d\n响应耗时: %d ms\n页面标题: %s",
                    rawUrl, resp.statusCode(), elapsed, title);
        } catch (Exception ex) {
            return "请求失败: " + ex.getMessage();
        }
    }
}
