package dev.portfolio.tasks.web;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves the Angular app shell for its client-side routes, so a refresh or a deep link to /board works.
 * Each response gets the request's CSP nonce in &lt;app-root ngCspNonce&gt;, which Angular puts on the styles it
 * injects. The page is never cached, because the nonce must differ on every load. Routes are listed
 * explicitly: unknown paths still return 404 instead of the app.
 */
@RestController
public class IndexPageController {

    private volatile String template;

    @GetMapping(value = {"/", "/index.html", "/login", "/board", "/activity"}, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> app(HttpServletRequest request) throws IOException {
        String page = template();
        if (page == null) {
            return ResponseEntity.notFound().build();
        }
        String nonce = (String) request.getAttribute(ContentSecurityPolicyFilter.NONCE_ATTRIBUTE);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(page.replace("<app-root>", "<app-root ngCspNonce=\"" + nonce + "\">"));
    }

    private String template() throws IOException {
        if (template == null) {
            ClassPathResource index = new ClassPathResource("static/index.html");
            if (!index.exists()) {
                return null;
            }
            try (InputStream in = index.getInputStream()) {
                template = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        return template;
    }
}
