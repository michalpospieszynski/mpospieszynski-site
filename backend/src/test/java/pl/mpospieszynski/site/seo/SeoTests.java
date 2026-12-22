package pl.mpospieszynski.site.seo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import pl.mpospieszynski.site.TestcontainersConfiguration;

/**
 * GET /sitemap.xml and /robots.txt against the dev sample content: published projects 101–104 (104 Polish only)
 * and draft 105. Its own context (and database), because it unpublishes a project.
 */
@SpringBootTest(properties = {
        "spring.flyway.locations=classpath:db/migration,classpath:db/dev",
        "site.base-url=https://example.test",
        "test.isolation=seo"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SeoTests {

    private static final String SITEMAP_NS = "http://www.sitemaps.org/schemas/sitemap/0.9";
    private static final String XHTML_NS = "http://www.w3.org/1999/xhtml";
    private static final String BASE = "https://example.test";
    private static final String PAYMENTS = "00000000-0000-4000-8000-000000000102";

    @Autowired
    MockMvc mvc;

    @Test
    void listsStaticPagesInBothLanguagesWithAlternates() throws Exception {
        Map<String, Map<String, String>> urls = sitemap();

        Map<String, String> home = Map.of("pl", BASE + "/", "en", BASE + "/en", "x-default", BASE + "/");
        assertThat(urls).containsEntry(BASE + "/", home).containsEntry(BASE + "/en", home);

        Map<String, String> about = Map.of("pl", BASE + "/o-mnie", "en", BASE + "/en/about", "x-default", BASE + "/o-mnie");
        assertThat(urls).containsEntry(BASE + "/o-mnie", about).containsEntry(BASE + "/en/about", about);
    }

    @Test
    void listsPublishedProjectsInBothLanguagesWithAlternates() throws Exception {
        String pl = BASE + "/projekty/system-zamowien";
        String en = BASE + "/en/projects/order-processing-api";
        Map<String, String> alternates = Map.of("pl", pl, "en", en, "x-default", pl);

        assertThat(sitemap()).containsEntry(pl, alternates).containsEntry(en, alternates);
    }

    @Test
    void listsAPolishOnlyProjectWithoutAnEnglishVersion() throws Exception {
        String pl = BASE + "/projekty/raporty-sprzedazy";

        Map<String, Map<String, String>> urls = sitemap();

        assertThat(urls).containsEntry(pl, Map.of("pl", pl, "x-default", pl));
        assertThat(urls.keySet()).doesNotContain(BASE + "/en/projects/raporty-sprzedazy");
    }

    @Test
    void leavesOutDraftsFilteredViewsAndTheAdmin() throws Exception {
        assertThat(sitemap().keySet())
                .noneMatch(url -> url.contains("szkic-projektu"))
                .noneMatch(url -> url.contains("?"))
                .noneMatch(url -> url.contains("/admin"));
    }

    @Test
    void followsPublishingWithoutWaitingForTheCacheToExpire() throws Exception {
        String url = BASE + "/projekty/migracja-platnosci";
        assertThat(sitemap()).containsKey(url);

        changeStatus("unpublish");
        assertThat(sitemap()).doesNotContainKey(url);

        changeStatus("publish");
        assertThat(sitemap()).containsKey(url);
    }

    @Test
    void robotsPointsToTheSitemapAndKeepsTheAdminOut() throws Exception {
        mvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(header().string("Cache-Control", containsString("max-age=60")))
                .andExpect(content().string("""
                        User-agent: *
                        Disallow: /admin

                        Sitemap: https://example.test/sitemap.xml
                        """));
    }

    private void changeStatus(String action) throws Exception {
        mvc.perform(post("/api/v1/admin/projects/" + PAYMENTS + "/" + action)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    /** Every `<url>`: its `<loc>` and its alternates by hreflang. Fails on a duplicate or malformed document. */
    private Map<String, Map<String, String>> sitemap() throws Exception {
        String xml = mvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(header().string("Cache-Control", containsString("max-age=60")))
                .andReturn().getResponse().getContentAsString();
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Element urlset = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml))).getDocumentElement();
        assertThat(urlset.getNamespaceURI()).isEqualTo(SITEMAP_NS);

        Map<String, Map<String, String>> result = new LinkedHashMap<>();
        NodeList urls = urlset.getElementsByTagNameNS(SITEMAP_NS, "url");
        for (int i = 0; i < urls.getLength(); i++) {
            Element url = (Element) urls.item(i);
            Map<String, String> alternates = new LinkedHashMap<>();
            NodeList links = url.getElementsByTagNameNS(XHTML_NS, "link");
            for (int j = 0; j < links.getLength(); j++) {
                Element link = (Element) links.item(j);
                assertThat(link.getAttribute("rel")).isEqualTo("alternate");
                alternates.put(link.getAttribute("hreflang"), link.getAttribute("href"));
            }
            String loc = url.getElementsByTagNameNS(SITEMAP_NS, "loc").item(0).getTextContent();
            assertThat(result.put(loc, alternates)).as("duplicate " + loc).isNull();
        }
        return result;
    }
}
