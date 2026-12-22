package pl.mpospieszynski.site.seo;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import pl.mpospieszynski.site.seo.domain.SitePage;
import pl.mpospieszynski.site.shared.i18n.SiteLocale;

/** The sitemap's paths are a copy of the frontend route table; a page added or renamed there fails here. */
class SitePageTest {

    private static final Path ROUTE_TABLE = Path.of("../frontend/src/app/core/i18n/route-table.ts");
    private static final Pattern ROUTE = Pattern.compile("(?m)^  (\\w+): \\{ pl: '([^']*)', en: '([^']*)' \\},$");

    @Test
    void matchesTheFrontendRouteTable() throws IOException {
        Map<String, String> frontend = new TreeMap<>();
        Matcher route = ROUTE.matcher(Files.readString(ROUTE_TABLE).replace("\r\n", "\n"));
        while (route.find()) {
            if (!route.group(1).equals("project")) { // one URL per project, covered by SeoTests
                frontend.put(route.group(1), url("", route.group(2)) + " " + url("/en", route.group(3)));
            }
        }

        Map<String, String> sitemap = new TreeMap<>();
        for (SitePage page : SitePage.values()) {
            sitemap.put(page.name().toLowerCase(), page.path(SiteLocale.PL) + " " + page.path(SiteLocale.EN));
        }

        assertThat(sitemap).isNotEmpty().isEqualTo(frontend);
    }

    private static String url(String prefix, String slug) {
        String path = slug.isEmpty() ? prefix : prefix + "/" + slug;
        return path.isEmpty() ? "/" : path;
    }
}
