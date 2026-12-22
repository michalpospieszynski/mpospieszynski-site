package pl.mpospieszynski.site.seo.domain;

import pl.mpospieszynski.site.shared.i18n.SiteLocale;

/**
 * The indexable static pages, with the slugs of frontend/src/app/core/i18n/route-table.ts (a test compares the
 * two). Polish lives at the root, English under /en.
 */
public enum SitePage {
    HOME("", ""),
    PROJECTS("projekty", "projects"),
    SKILLS("umiejetnosci", "skills"),
    SERVICES("uslugi", "services"),
    ABOUT("o-mnie", "about"),
    CONTACT("kontakt", "contact"),
    PRIVACY("polityka-prywatnosci", "privacy");

    private final String pl;
    private final String en;

    SitePage(String pl, String en) {
        this.pl = pl;
        this.en = en;
    }

    /** Site-relative path, e.g. `/o-mnie`, `/en/about`; Home is `/` and `/en`. */
    public String path(SiteLocale lang) {
        return switch (lang) {
            case PL -> "/" + pl;
            case EN -> en.isEmpty() ? "/en" : "/en/" + en;
        };
    }
}
