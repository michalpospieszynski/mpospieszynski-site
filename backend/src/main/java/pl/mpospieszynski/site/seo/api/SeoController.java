package pl.mpospieszynski.site.seo.api;

import io.swagger.v3.oas.annotations.Hidden;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.mpospieszynski.site.seo.domain.Sitemap;
import pl.mpospieszynski.site.shared.i18n.SiteLocale;
import pl.mpospieszynski.site.shared.web.PublicCaching;

/** The files crawlers read at the site root; the tunnel routes both paths here (infra/cloudflared/config.yml). */
@Hidden
@RestController
class SeoController {

    private final Sitemap sitemap;
    private final String baseUrl;

    SeoController(Sitemap sitemap, @Value("${site.base-url}") String baseUrl) {
        this.sitemap = sitemap;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @GetMapping(path = "/sitemap.xml", produces = "application/xml;charset=UTF-8")
    ResponseEntity<String> sitemap() {
        StringBuilder xml = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">
                """);
        for (Map<SiteLocale, String> page : sitemap.pages()) {
            String alternates = alternates(page);
            page.values().forEach(path -> xml.append("  <url>\n    <loc>").append(baseUrl).append(path)
                    .append("</loc>\n").append(alternates).append("  </url>\n"));
        }
        xml.append("</urlset>\n");
        return ResponseEntity.ok().cacheControl(PublicCaching.READ).body(xml.toString());
    }

    @GetMapping(path = "/robots.txt", produces = "text/plain;charset=UTF-8")
    ResponseEntity<String> robots() {
        return ResponseEntity.ok().cacheControl(PublicCaching.READ).body("""
                User-agent: *
                Disallow: /admin

                Sitemap: %s/sitemap.xml
                """.formatted(baseUrl));
    }

    /** The same links as the pages' own head: each language version, and x-default pointing to Polish. */
    private String alternates(Map<SiteLocale, String> page) {
        StringBuilder links = new StringBuilder();
        page.forEach((lang, path) -> links.append(alternate(lang.code(), path)));
        return links.append(alternate("x-default", page.get(SiteLocale.DEFAULT))).toString();
    }

    /** No escaping needed: paths are fixed slugs or project slugs, which the database limits to [a-z0-9-]. */
    private String alternate(String hreflang, String path) {
        return "    <xhtml:link rel=\"alternate\" hreflang=\"%s\" href=\"%s%s\"/>\n".formatted(hreflang, baseUrl, path);
    }
}
