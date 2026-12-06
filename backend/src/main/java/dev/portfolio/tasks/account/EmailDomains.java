package dev.portfolio.tasks.account;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Set;
import javax.naming.Context;
import javax.naming.NameNotFoundException;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Cheap checks before an email code is sent: the domain is not a throwaway-inbox service (the open-source
 * disposable-email-domains list, CC0) and its DNS says it accepts mail. Only the code proves that the
 * address really belongs to the person.
 */
@Component
public class EmailDomains {

    /** What DNS says about a domain. UNKNOWN (a timeout, say) lets the sign-up through rather than blocking it. */
    public enum Mail { ACCEPTED, NONE, UNKNOWN }

    @FunctionalInterface
    public interface Resolver {
        Mail lookup(String domain);
    }

    static final String LIST = "/disposable-email-domains.txt";

    private final Set<String> disposable;
    private final Resolver resolver;

    @Autowired
    public EmailDomains() {
        this(EmailDomains::dns);
    }

    public EmailDomains(Resolver resolver) {
        this.disposable = load();
        this.resolver = resolver;
    }

    static String domainOf(String email) {
        return email.substring(email.lastIndexOf('@') + 1).strip().toLowerCase(Locale.ROOT);
    }

    /** True for listed domains and their subdomains (anything.mailinator.com). */
    public boolean disposable(String email) {
        String domain = domainOf(email);
        while (true) {
            if (disposable.contains(domain)) {
                return true;
            }
            int dot = domain.indexOf('.');
            if (dot < 0) {
                return false;
            }
            domain = domain.substring(dot + 1);
        }
    }

    public boolean acceptsMail(String email) {
        return resolver.lookup(domainOf(email)) != Mail.NONE;
    }

    /**
     * MX records, or an A/AAAA record (the implicit MX of RFC 5321). A "null MX" (RFC 7505: priority 0, host ".")
     * means the domain says it takes no mail.
     */
    static Mail dns(String domain) {
        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        env.put("com.sun.jndi.dns.timeout.initial", "1500");
        env.put("com.sun.jndi.dns.timeout.retries", "2");
        DirContext dns = null;
        try {
            dns = new InitialDirContext(env);
            Attributes records = dns.getAttributes("dns:/" + domain, new String[] {"MX", "A", "AAAA", "CNAME"});
            Attribute mx = records.get("MX");
            if (mx != null && mx.size() > 0) {
                boolean nullMx = mx.size() == 1 && String.valueOf(mx.get()).strip().matches("0\\s+\\.?");
                return nullMx ? Mail.NONE : Mail.ACCEPTED;
            }
            if (present(records.get("A")) || present(records.get("AAAA"))) {
                return Mail.ACCEPTED;
            }
            // An alias: the real records sit elsewhere. Not worth a second lookup chain; let it through.
            return present(records.get("CNAME")) ? Mail.UNKNOWN : Mail.NONE;
        } catch (NameNotFoundException e) {
            return Mail.NONE;
        } catch (NamingException | RuntimeException e) {
            return Mail.UNKNOWN;
        } finally {
            if (dns != null) {
                try {
                    dns.close();
                } catch (NamingException ignored) {
                    // nothing to clean up
                }
            }
        }
    }

    private static boolean present(Attribute attribute) {
        return attribute != null && attribute.size() > 0;
    }

    private static Set<String> load() {
        try (InputStream in = EmailDomains.class.getResourceAsStream(LIST)) {
            if (in == null) {
                throw new IllegalStateException(LIST + " is missing from the classpath");
            }
            Set<String> domains = new HashSet<>();
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = reader.readLine()) != null; ) {
                String domain = line.strip().toLowerCase(Locale.ROOT);
                if (!domain.isEmpty() && !domain.startsWith("#")) {
                    domains.add(domain);
                }
            }
            return Set.copyOf(domains);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
