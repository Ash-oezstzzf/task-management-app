package dev.portfolio.tasks.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Acts like the Angular app in a browser: keeps the cookies the server sets and echoes the XSRF-TOKEN cookie
 * in the X-XSRF-TOKEN header, as Angular's HttpClient does.
 */
public final class Browser {

    public static final String SESSION = "__Host-taskflow-session";
    public static final String XSRF = "XSRF-TOKEN";

    private final MockMvc mvc;
    private final Map<String, Cookie> cookies = new LinkedHashMap<>();

    public Browser(MockMvc mvc) {
        this.mvc = mvc;
    }

    /** Opens the app once, which hands out the CSRF cookie. */
    public Browser open() throws Exception {
        perform(get("/api/auth/session"));
        return this;
    }

    public ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        if (!cookies.isEmpty()) {
            request.cookie(cookies.values().toArray(Cookie[]::new));
        }
        Cookie xsrf = cookies.get(XSRF);
        if (xsrf != null) {
            request.header("X-XSRF-TOKEN", xsrf.getValue());
        }
        request.contentType(MediaType.APPLICATION_JSON);
        ResultActions result = mvc.perform(request);
        keep(result.andReturn().getResponse());
        return result;
    }

    public ResultActions register(String email, String password) throws Exception {
        return perform(post("/api/auth/register").content(credentials(email, password)));
    }

    public ResultActions login(String email, String password) throws Exception {
        return perform(post("/api/auth/login").content(credentials(email, password)));
    }

    public String cookie(String name) {
        Cookie cookie = cookies.get(name);
        return cookie == null ? null : cookie.getValue();
    }

    public void setCookie(String name, String value) {
        cookies.put(name, new Cookie(name, value));
    }

    public static String credentials(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private void keep(MockHttpServletResponse response) {
        for (Cookie cookie : response.getCookies()) {
            if (cookie.getMaxAge() == 0 || cookie.getValue().isEmpty()) {
                cookies.remove(cookie.getName());
            } else {
                cookies.put(cookie.getName(), cookie);
            }
        }
    }
}
