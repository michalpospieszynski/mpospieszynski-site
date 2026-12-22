package pl.mpospieszynski.site.seo.domain;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import pl.mpospieszynski.site.projects.domain.ProjectCatalog;
import pl.mpospieszynski.site.projects.domain.ProjectSummary;
import pl.mpospieszynski.site.shared.i18n.SiteLocale;

/**
 * Every indexable page with its language versions (docs/ARCHITECTURE.md §6, SEO for two languages). Projects come
 * from the public catalog, whose cache admin writes clear, so nothing is cached here.
 */
@Service
public class Sitemap {

    private final ProjectCatalog projects;

    public Sitemap(ProjectCatalog projects) {
        this.projects = projects;
    }

    /** One entry per page: its site-relative path in each language it exists in (always Polish). */
    public List<Map<SiteLocale, String>> pages() {
        return Stream.concat(
                        Stream.of(SitePage.values()).map(Sitemap::staticPage),
                        projects.list(SiteLocale.DEFAULT, null, null, null).stream().map(Sitemap::project))
                .toList();
    }

    private static Map<SiteLocale, String> staticPage(SitePage page) {
        Map<SiteLocale, String> paths = new TreeMap<>();
        for (SiteLocale lang : SiteLocale.values()) {
            paths.put(lang, page.path(lang));
        }
        return paths;
    }

    /** Without an English translation there is no English page, so no English URL either. */
    private static Map<SiteLocale, String> project(ProjectSummary project) {
        Map<SiteLocale, String> paths = new TreeMap<>();
        paths.put(SiteLocale.PL, SitePage.PROJECTS.path(SiteLocale.PL) + "/" + project.plSlug());
        if (project.enSlug() != null) {
            paths.put(SiteLocale.EN, SitePage.PROJECTS.path(SiteLocale.EN) + "/" + project.enSlug());
        }
        return paths;
    }
}
