import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class ThemeConfig {

    public enum Mode { LIGHT, DARK }

    private static final Map<String, String> LIGHT_COLORS = buildLightMap();
    private static final Map<String, String> DARK_COLORS  = buildDarkMap();

    private static Map<String, String> buildLightMap() {
        Map<String, String> m = new LinkedHashMap<>();
        // Primaire
        m.put("primary",          ThemeConfigLight.PRIMARY);
        m.put("primary-hover",    ThemeConfigLight.PRIMARY_HOVER);
        m.put("primary-active",   ThemeConfigLight.PRIMARY_ACTIVE);
        m.put("primary-subtle",   ThemeConfigLight.PRIMARY_SUBTLE);
        m.put("primary-disabled", ThemeConfigLight.PRIMARY_DISABLED);
        // Secondaire / accent
        m.put("secondary",        ThemeConfigLight.SECONDARY);
        m.put("secondary-hover",  ThemeConfigLight.SECONDARY_HOVER);
        m.put("secondary-active", ThemeConfigLight.SECONDARY_ACTIVE);
        m.put("secondary-subtle", ThemeConfigLight.SECONDARY_SUBTLE);
        m.put("accent",           ThemeConfigLight.ACCENT);
        m.put("accent-hover",     ThemeConfigLight.ACCENT_HOVER);
        m.put("accent-active",    ThemeConfigLight.ACCENT_ACTIVE);
        m.put("accent-subtle",    ThemeConfigLight.ACCENT_SUBTLE);

        // Palette institutionnelle
        m.put("institutional-blue",         ThemeConfigLight.INSTITUTIONAL_BLUE);
        m.put("institutional-blue-dark",    ThemeConfigLight.INSTITUTIONAL_BLUE_DARK);
        m.put("institutional-blue-deep",    ThemeConfigLight.INSTITUTIONAL_BLUE_DEEP);
        m.put("institutional-blue-light",   ThemeConfigLight.INSTITUTIONAL_BLUE_LIGHT);
        m.put("institutional-blue-600",     ThemeConfigLight.INSTITUTIONAL_BLUE_600);
        m.put("institutional-blue-700",     ThemeConfigLight.INSTITUTIONAL_BLUE_700);
        m.put("institutional-blue-soft",    ThemeConfigLight.INSTITUTIONAL_BLUE_SOFT);
        m.put("institutional-blue-pale",    ThemeConfigLight.INSTITUTIONAL_BLUE_PALE);
        m.put("institutional-blue-rgb",     ThemeConfigLight.INSTITUTIONAL_BLUE_RGB);

        m.put("institutional-navy-950",     ThemeConfigLight.INSTITUTIONAL_NAVY_950);
        m.put("institutional-navy-900",     ThemeConfigLight.INSTITUTIONAL_NAVY_900);
        m.put("institutional-navy-800",     ThemeConfigLight.INSTITUTIONAL_NAVY_800);
        m.put("institutional-navy-700",     ThemeConfigLight.INSTITUTIONAL_NAVY_700);
        m.put("institutional-navy-600",     ThemeConfigLight.INSTITUTIONAL_NAVY_600);
        m.put("institutional-navy-100",     ThemeConfigLight.INSTITUTIONAL_NAVY_100);
        m.put("institutional-navy-50",      ThemeConfigLight.INSTITUTIONAL_NAVY_50);
        m.put("institutional-gold-600",     ThemeConfigLight.INSTITUTIONAL_GOLD_600);
        m.put("institutional-gold-500",     ThemeConfigLight.INSTITUTIONAL_GOLD_500);
        m.put("institutional-gold-400",     ThemeConfigLight.INSTITUTIONAL_GOLD_400);
        m.put("institutional-gold-100",     ThemeConfigLight.INSTITUTIONAL_GOLD_100);

        m.put("institutional-yellow",       ThemeConfigLight.INSTITUTIONAL_YELLOW);
        m.put("institutional-yellow-light", ThemeConfigLight.INSTITUTIONAL_YELLOW_LIGHT);
        m.put("institutional-yellow-400",   ThemeConfigLight.INSTITUTIONAL_YELLOW_400);
        m.put("institutional-yellow-dark",  ThemeConfigLight.INSTITUTIONAL_YELLOW_DARK);
        m.put("institutional-yellow-deep",  ThemeConfigLight.INSTITUTIONAL_YELLOW_DEEP);
        m.put("institutional-yellow-soft",  ThemeConfigLight.INSTITUTIONAL_YELLOW_SOFT);
        m.put("institutional-yellow-pale",  ThemeConfigLight.INSTITUTIONAL_YELLOW_PALE);
        m.put("institutional-yellow-rgb",   ThemeConfigLight.INSTITUTIONAL_YELLOW_RGB);

        m.put("institutional-red",          ThemeConfigLight.INSTITUTIONAL_RED);
        m.put("institutional-red-dark",     ThemeConfigLight.INSTITUTIONAL_RED_DARK);
        m.put("institutional-red-light",    ThemeConfigLight.INSTITUTIONAL_RED_LIGHT);
        m.put("institutional-red-soft",     ThemeConfigLight.INSTITUTIONAL_RED_SOFT);
        m.put("institutional-red-pale",     ThemeConfigLight.INSTITUTIONAL_RED_PALE);
        m.put("institutional-red-rgb",      ThemeConfigLight.INSTITUTIONAL_RED_RGB);

        m.put("institutional-slate-900",    ThemeConfigLight.INSTITUTIONAL_SLATE_900);
        m.put("institutional-slate-700",    ThemeConfigLight.INSTITUTIONAL_SLATE_700);
        m.put("institutional-slate-600",    ThemeConfigLight.INSTITUTIONAL_SLATE_600);
        m.put("institutional-slate-400",    ThemeConfigLight.INSTITUTIONAL_SLATE_400);
        m.put("institutional-slate-200",    ThemeConfigLight.INSTITUTIONAL_SLATE_200);
        m.put("institutional-slate-100",    ThemeConfigLight.INSTITUTIONAL_SLATE_100);
        m.put("institutional-slate-50",     ThemeConfigLight.INSTITUTIONAL_SLATE_50);

        // Fonds
        m.put("background",       ThemeConfigLight.BACKGROUND);
        m.put("background-alt",   ThemeConfigLight.BACKGROUND_ALT);
        m.put("surface",          ThemeConfigLight.SURFACE);
        m.put("surface-alt",      ThemeConfigLight.SURFACE_ALT);
        m.put("surface-hover",    ThemeConfigLight.SURFACE_HOVER);
        m.put("surface-active",   ThemeConfigLight.SURFACE_ACTIVE);
        m.put("overlay",          ThemeConfigLight.OVERLAY);
        // Texte
        m.put("text-primary",     ThemeConfigLight.TEXT_PRIMARY);
        m.put("text-secondary",   ThemeConfigLight.TEXT_SECONDARY);
        m.put("text-disabled",    ThemeConfigLight.TEXT_DISABLED);
        m.put("text-on-primary",  ThemeConfigLight.TEXT_ON_PRIMARY);
        m.put("link",             ThemeConfigLight.LINK);
        m.put("link-hover",       ThemeConfigLight.LINK_HOVER);
        m.put("link-active",      ThemeConfigLight.LINK_ACTIVE);
        m.put("link-visited",     ThemeConfigLight.LINK_VISITED);
        // Bordures
        m.put("border",           ThemeConfigLight.BORDER);
        m.put("border-focus",     ThemeConfigLight.BORDER_FOCUS);
        m.put("divider",          ThemeConfigLight.DIVIDER);
        // Sémantiques
        m.put("success",          ThemeConfigLight.SUCCESS);
        m.put("success-hover",    ThemeConfigLight.SUCCESS_HOVER);
        m.put("success-active",   ThemeConfigLight.SUCCESS_ACTIVE);
        m.put("success-subtle",   ThemeConfigLight.SUCCESS_SUBTLE);
        m.put("success-light",    ThemeConfigLight.SUCCESS_LIGHT);
        m.put("warning",          ThemeConfigLight.WARNING);
        m.put("warning-hover",    ThemeConfigLight.WARNING_HOVER);
        m.put("warning-active",   ThemeConfigLight.WARNING_ACTIVE);
        m.put("warning-subtle",   ThemeConfigLight.WARNING_SUBTLE);
        m.put("warning-light",    ThemeConfigLight.WARNING_LIGHT);
        m.put("error",            ThemeConfigLight.ERROR);
        m.put("error-hover",      ThemeConfigLight.ERROR_HOVER);
        m.put("error-active",     ThemeConfigLight.ERROR_ACTIVE);
        m.put("error-subtle",     ThemeConfigLight.ERROR_SUBTLE);
        m.put("error-light",      ThemeConfigLight.ERROR_LIGHT);
        m.put("info",             ThemeConfigLight.INFO);
        m.put("info-hover",       ThemeConfigLight.INFO_HOVER);
        m.put("info-active",      ThemeConfigLight.INFO_ACTIVE);
        m.put("info-subtle",      ThemeConfigLight.INFO_SUBTLE);
        m.put("info-light",       ThemeConfigLight.INFO_LIGHT);
        // Couleurs nommées
        m.put("purple",           ThemeConfigLight.PURPLE);
        m.put("purple-hover",     ThemeConfigLight.PURPLE_HOVER);
        m.put("purple-active",    ThemeConfigLight.PURPLE_ACTIVE);
        m.put("pink",             ThemeConfigLight.PINK);
        m.put("pink-hover",       ThemeConfigLight.PINK_HOVER);
        m.put("pink-active",      ThemeConfigLight.PINK_ACTIVE);
        m.put("teal",             ThemeConfigLight.TEAL);
        m.put("teal-hover",       ThemeConfigLight.TEAL_HOVER);
        m.put("teal-active",      ThemeConfigLight.TEAL_ACTIVE);
        m.put("cyan",             ThemeConfigLight.CYAN);
        m.put("cyan-hover",       ThemeConfigLight.CYAN_HOVER);
        m.put("cyan-active",      ThemeConfigLight.CYAN_ACTIVE);
        m.put("indigo",           ThemeConfigLight.INDIGO);
        m.put("indigo-hover",     ThemeConfigLight.INDIGO_HOVER);
        m.put("indigo-active",    ThemeConfigLight.INDIGO_ACTIVE);
        m.put("lime",             ThemeConfigLight.LIME);
        m.put("lime-hover",       ThemeConfigLight.LIME_HOVER);
        m.put("rose",             ThemeConfigLight.ROSE);
        m.put("rose-hover",       ThemeConfigLight.ROSE_HOVER);
        m.put("red",              ThemeConfigLight.RED);
        m.put("yellow",           ThemeConfigLight.YELLOW);
        m.put("blue",             ThemeConfigLight.BLUE);
        m.put("green",            ThemeConfigLight.GREEN);
        m.put("orange",           ThemeConfigLight.ORANGE);
        m.put("violet",           ThemeConfigLight.VIOLET);
        // Divers
        m.put("shadow",           ThemeConfigLight.SHADOW);
        m.put("focus-ring",       ThemeConfigLight.FOCUS_RING);
        m.put("focus-visible",    ThemeConfigLight.FOCUS_VISIBLE);
        m.put("outline",          ThemeConfigLight.OUTLINE);
        m.put("selection-bg",     ThemeConfigLight.SELECTION_BG);
        m.put("selection-text",   ThemeConfigLight.SELECTION_TEXT);
        m.put("skeleton",         ThemeConfigLight.SKELETON);
        m.put("skeleton-highlight", ThemeConfigLight.SKELETON_HIGHLIGHT);
        m.put("code-bg",          ThemeConfigLight.CODE_BG);
        m.put("code-text",        ThemeConfigLight.CODE_TEXT);
        m.put("code-border",      ThemeConfigLight.CODE_BORDER);
        // États
        m.put("disabled-bg",      ThemeConfigLight.DISABLED_BG);
        m.put("disabled-border",  ThemeConfigLight.DISABLED_BORDER);
        m.put("disabled-text",    ThemeConfigLight.DISABLED_TEXT);
        m.put("disabled-opacity", ThemeConfigLight.DISABLED_OPACITY);
        // Composants
        m.put("card-bg",          ThemeConfigLight.CARD_BG);
        m.put("card-border",      ThemeConfigLight.CARD_BORDER);
        m.put("card-hover",       ThemeConfigLight.CARD_HOVER);
        m.put("card-header-bg",   ThemeConfigLight.CARD_HEADER_BG);
        m.put("input-bg",         ThemeConfigLight.INPUT_BG);
        m.put("input-border",     ThemeConfigLight.INPUT_BORDER);
        m.put("input-border-focus", ThemeConfigLight.INPUT_BORDER_FOCUS);
        m.put("input-placeholder", ThemeConfigLight.INPUT_PLACEHOLDER);
        m.put("input-text",       ThemeConfigLight.INPUT_TEXT);
        m.put("input-disabled-bg", ThemeConfigLight.INPUT_DISABLED_BG);
        m.put("table-header-bg",  ThemeConfigLight.TABLE_HEADER_BG);
        m.put("table-row-hover",  ThemeConfigLight.TABLE_ROW_HOVER);
        m.put("table-striped-bg", ThemeConfigLight.TABLE_STRIPED_BG);
        m.put("table-border",     ThemeConfigLight.TABLE_BORDER);
        m.put("sidebar-bg",       ThemeConfigLight.SIDEBAR_BG);
        m.put("sidebar-text",     ThemeConfigLight.SIDEBAR_TEXT);
        m.put("sidebar-hover",    ThemeConfigLight.SIDEBAR_HOVER);
        m.put("sidebar-active",   ThemeConfigLight.SIDEBAR_ACTIVE);
        m.put("sidebar-border",   ThemeConfigLight.SIDEBAR_BORDER);
        m.put("header-bg",        ThemeConfigLight.HEADER_BG);
        m.put("header-text",      ThemeConfigLight.HEADER_TEXT);
        m.put("header-border",    ThemeConfigLight.HEADER_BORDER);
        m.put("footer-bg",        ThemeConfigLight.FOOTER_BG);
        m.put("footer-text",      ThemeConfigLight.FOOTER_TEXT);
        m.put("modal-bg",         ThemeConfigLight.MODAL_BG);
        m.put("modal-overlay",    ThemeConfigLight.MODAL_OVERLAY);
        m.put("modal-border",     ThemeConfigLight.MODAL_BORDER);
        m.put("dropdown-bg",      ThemeConfigLight.DROPDOWN_BG);
        m.put("dropdown-border",  ThemeConfigLight.DROPDOWN_BORDER);
        m.put("dropdown-hover",   ThemeConfigLight.DROPDOWN_HOVER);
        m.put("tooltip-bg",       ThemeConfigLight.TOOLTIP_BG);
        m.put("tooltip-text",     ThemeConfigLight.TOOLTIP_TEXT);
        m.put("tooltip-border",   ThemeConfigLight.TOOLTIP_BORDER);
        m.put("toast-bg",         ThemeConfigLight.TOAST_BG);
        m.put("toast-text",       ThemeConfigLight.TOAST_TEXT);
        m.put("alert-info-bg",    ThemeConfigLight.ALERT_INFO_BG);
        m.put("alert-info-border", ThemeConfigLight.ALERT_INFO_BORDER);
        m.put("alert-info-text",  ThemeConfigLight.ALERT_INFO_TEXT);
        m.put("alert-success-bg", ThemeConfigLight.ALERT_SUCCESS_BG);
        m.put("alert-success-border", ThemeConfigLight.ALERT_SUCCESS_BORDER);
        m.put("alert-success-text", ThemeConfigLight.ALERT_SUCCESS_TEXT);
        m.put("alert-warning-bg", ThemeConfigLight.ALERT_WARNING_BG);
        m.put("alert-warning-border", ThemeConfigLight.ALERT_WARNING_BORDER);
        m.put("alert-warning-text", ThemeConfigLight.ALERT_WARNING_TEXT);
        m.put("alert-error-bg",   ThemeConfigLight.ALERT_ERROR_BG);
        m.put("alert-error-border", ThemeConfigLight.ALERT_ERROR_BORDER);
        m.put("alert-error-text", ThemeConfigLight.ALERT_ERROR_TEXT);
        m.put("badge-bg",         ThemeConfigLight.BADGE_BG);
        m.put("badge-text",       ThemeConfigLight.BADGE_TEXT);
        m.put("kbd-bg",           ThemeConfigLight.KBD_BG);
        m.put("kbd-text",         ThemeConfigLight.KBD_TEXT);
        m.put("mark-bg",          ThemeConfigLight.MARK_BG);
        m.put("mark-text",        ThemeConfigLight.MARK_TEXT);
        // Utilitaires
        m.put("white",            ThemeConfigLight.WHITE);
        m.put("black",            ThemeConfigLight.BLACK);
        m.put("transparent",      ThemeConfigLight.TRANSPARENT);
        // Échelles
        m.put("gray-50",          ThemeConfigLight.GRAY_50);
        m.put("gray-100",         ThemeConfigLight.GRAY_100);
        m.put("gray-200",         ThemeConfigLight.GRAY_200);
        m.put("gray-300",         ThemeConfigLight.GRAY_300);
        m.put("gray-400",         ThemeConfigLight.GRAY_400);
        m.put("gray-500",         ThemeConfigLight.GRAY_500);
        m.put("gray-600",         ThemeConfigLight.GRAY_600);
        m.put("gray-700",         ThemeConfigLight.GRAY_700);
        m.put("gray-800",         ThemeConfigLight.GRAY_800);
        m.put("gray-900",         ThemeConfigLight.GRAY_900);
        m.put("slate-50",         ThemeConfigLight.SLATE_50);
        m.put("slate-100",        ThemeConfigLight.SLATE_100);
        m.put("slate-200",        ThemeConfigLight.SLATE_200);
        m.put("slate-300",        ThemeConfigLight.SLATE_300);
        m.put("slate-400",        ThemeConfigLight.SLATE_400);
        m.put("slate-500",        ThemeConfigLight.SLATE_500);
        m.put("slate-600",        ThemeConfigLight.SLATE_600);
        m.put("slate-700",        ThemeConfigLight.SLATE_700);
        m.put("slate-800",        ThemeConfigLight.SLATE_800);
        m.put("slate-900",        ThemeConfigLight.SLATE_900);
        // Graphiques
        m.put("chart-1",          ThemeConfigLight.CHART_1);
        m.put("chart-2",          ThemeConfigLight.CHART_2);
        m.put("chart-3",          ThemeConfigLight.CHART_3);
        m.put("chart-4",          ThemeConfigLight.CHART_4);
        m.put("chart-5",          ThemeConfigLight.CHART_5);
        m.put("chart-6",          ThemeConfigLight.CHART_6);
        m.put("chart-7",          ThemeConfigLight.CHART_7);
        m.put("chart-8",          ThemeConfigLight.CHART_8);
        // Données
        m.put("data-positive",    ThemeConfigLight.DATA_POSITIVE);
        m.put("data-negative",    ThemeConfigLight.DATA_NEGATIVE);
        m.put("data-neutral",     ThemeConfigLight.DATA_NEUTRAL);
        // Scrollbar
        m.put("scrollbar-track",  ThemeConfigLight.SCROLLBAR_TRACK);
        m.put("scrollbar-thumb",  ThemeConfigLight.SCROLLBAR_THUMB);
        m.put("scrollbar-thumb-hover", ThemeConfigLight.SCROLLBAR_THUMB_HOVER);
        return Collections.unmodifiableMap(m);
    }

    private static Map<String, String> buildDarkMap() {
        Map<String, String> m = new LinkedHashMap<>();
        // Primaire
        m.put("primary",          ThemeConfigDark.PRIMARY);
        m.put("primary-hover",    ThemeConfigDark.PRIMARY_HOVER);
        m.put("primary-active",   ThemeConfigDark.PRIMARY_ACTIVE);
        m.put("primary-subtle",   ThemeConfigDark.PRIMARY_SUBTLE);
        m.put("primary-disabled", ThemeConfigDark.PRIMARY_DISABLED);
        // Secondaire / accent
        m.put("secondary",        ThemeConfigDark.SECONDARY);
        m.put("secondary-hover",  ThemeConfigDark.SECONDARY_HOVER);
        m.put("secondary-active", ThemeConfigDark.SECONDARY_ACTIVE);
        m.put("secondary-subtle", ThemeConfigDark.SECONDARY_SUBTLE);
        m.put("accent",           ThemeConfigDark.ACCENT);
        m.put("accent-hover",     ThemeConfigDark.ACCENT_HOVER);
        m.put("accent-active",    ThemeConfigDark.ACCENT_ACTIVE);
        m.put("accent-subtle",    ThemeConfigDark.ACCENT_SUBTLE);

        // Palette institutionnelle
        m.put("institutional-blue",         ThemeConfigDark.INSTITUTIONAL_BLUE);
        m.put("institutional-blue-dark",    ThemeConfigDark.INSTITUTIONAL_BLUE_DARK);
        m.put("institutional-blue-deep",    ThemeConfigDark.INSTITUTIONAL_BLUE_DEEP);
        m.put("institutional-blue-light",   ThemeConfigDark.INSTITUTIONAL_BLUE_LIGHT);
        m.put("institutional-blue-600",     ThemeConfigDark.INSTITUTIONAL_BLUE_600);
        m.put("institutional-blue-700",     ThemeConfigDark.INSTITUTIONAL_BLUE_700);
        m.put("institutional-blue-soft",    ThemeConfigDark.INSTITUTIONAL_BLUE_SOFT);
        m.put("institutional-blue-pale",    ThemeConfigDark.INSTITUTIONAL_BLUE_PALE);
        m.put("institutional-blue-rgb",     ThemeConfigDark.INSTITUTIONAL_BLUE_RGB);

        m.put("institutional-navy-950",     ThemeConfigDark.INSTITUTIONAL_NAVY_950);
        m.put("institutional-navy-900",     ThemeConfigDark.INSTITUTIONAL_NAVY_900);
        m.put("institutional-navy-800",     ThemeConfigDark.INSTITUTIONAL_NAVY_800);
        m.put("institutional-navy-700",     ThemeConfigDark.INSTITUTIONAL_NAVY_700);
        m.put("institutional-navy-600",     ThemeConfigDark.INSTITUTIONAL_NAVY_600);
        m.put("institutional-navy-100",     ThemeConfigDark.INSTITUTIONAL_NAVY_100);
        m.put("institutional-navy-50",      ThemeConfigDark.INSTITUTIONAL_NAVY_50);
        m.put("institutional-gold-600",     ThemeConfigDark.INSTITUTIONAL_GOLD_600);
        m.put("institutional-gold-500",     ThemeConfigDark.INSTITUTIONAL_GOLD_500);
        m.put("institutional-gold-400",     ThemeConfigDark.INSTITUTIONAL_GOLD_400);
        m.put("institutional-gold-100",     ThemeConfigDark.INSTITUTIONAL_GOLD_100);

        m.put("institutional-yellow",       ThemeConfigDark.INSTITUTIONAL_YELLOW);
        m.put("institutional-yellow-light", ThemeConfigDark.INSTITUTIONAL_YELLOW_LIGHT);
        m.put("institutional-yellow-400",   ThemeConfigDark.INSTITUTIONAL_YELLOW_400);
        m.put("institutional-yellow-dark",  ThemeConfigDark.INSTITUTIONAL_YELLOW_DARK);
        m.put("institutional-yellow-deep",  ThemeConfigDark.INSTITUTIONAL_YELLOW_DEEP);
        m.put("institutional-yellow-soft",  ThemeConfigDark.INSTITUTIONAL_YELLOW_SOFT);
        m.put("institutional-yellow-pale",  ThemeConfigDark.INSTITUTIONAL_YELLOW_PALE);
        m.put("institutional-yellow-rgb",   ThemeConfigDark.INSTITUTIONAL_YELLOW_RGB);

        m.put("institutional-red",          ThemeConfigDark.INSTITUTIONAL_RED);
        m.put("institutional-red-dark",     ThemeConfigDark.INSTITUTIONAL_RED_DARK);
        m.put("institutional-red-light",    ThemeConfigDark.INSTITUTIONAL_RED_LIGHT);
        m.put("institutional-red-soft",     ThemeConfigDark.INSTITUTIONAL_RED_SOFT);
        m.put("institutional-red-pale",     ThemeConfigDark.INSTITUTIONAL_RED_PALE);
        m.put("institutional-red-rgb",      ThemeConfigDark.INSTITUTIONAL_RED_RGB);

        m.put("institutional-slate-900",    ThemeConfigDark.INSTITUTIONAL_SLATE_900);
        m.put("institutional-slate-700",    ThemeConfigDark.INSTITUTIONAL_SLATE_700);
        m.put("institutional-slate-600",    ThemeConfigDark.INSTITUTIONAL_SLATE_600);
        m.put("institutional-slate-400",    ThemeConfigDark.INSTITUTIONAL_SLATE_400);
        m.put("institutional-slate-200",    ThemeConfigDark.INSTITUTIONAL_SLATE_200);
        m.put("institutional-slate-100",    ThemeConfigDark.INSTITUTIONAL_SLATE_100);
        m.put("institutional-slate-50",     ThemeConfigDark.INSTITUTIONAL_SLATE_50);

        // Fonds
        m.put("background",       ThemeConfigDark.BACKGROUND);
        m.put("background-alt",   ThemeConfigDark.BACKGROUND_ALT);
        m.put("surface",          ThemeConfigDark.SURFACE);
        m.put("surface-alt",      ThemeConfigDark.SURFACE_ALT);
        m.put("surface-hover",    ThemeConfigDark.SURFACE_HOVER);
        m.put("surface-active",   ThemeConfigDark.SURFACE_ACTIVE);
        m.put("overlay",          ThemeConfigDark.OVERLAY);
        // Texte
        m.put("text-primary",     ThemeConfigDark.TEXT_PRIMARY);
        m.put("text-secondary",   ThemeConfigDark.TEXT_SECONDARY);
        m.put("text-disabled",    ThemeConfigDark.TEXT_DISABLED);
        m.put("text-on-primary",  ThemeConfigDark.TEXT_ON_PRIMARY);
        m.put("link",             ThemeConfigDark.LINK);
        m.put("link-hover",       ThemeConfigDark.LINK_HOVER);
        m.put("link-active",      ThemeConfigDark.LINK_ACTIVE);
        m.put("link-visited",     ThemeConfigDark.LINK_VISITED);
        // Bordures
        m.put("border",           ThemeConfigDark.BORDER);
        m.put("border-focus",     ThemeConfigDark.BORDER_FOCUS);
        m.put("divider",          ThemeConfigDark.DIVIDER);
        // Sémantiques
        m.put("success",          ThemeConfigDark.SUCCESS);
        m.put("success-hover",    ThemeConfigDark.SUCCESS_HOVER);
        m.put("success-active",   ThemeConfigDark.SUCCESS_ACTIVE);
        m.put("success-subtle",   ThemeConfigDark.SUCCESS_SUBTLE);
        m.put("success-light",    ThemeConfigDark.SUCCESS_LIGHT);
        m.put("warning",          ThemeConfigDark.WARNING);
        m.put("warning-hover",    ThemeConfigDark.WARNING_HOVER);
        m.put("warning-active",   ThemeConfigDark.WARNING_ACTIVE);
        m.put("warning-subtle",   ThemeConfigDark.WARNING_SUBTLE);
        m.put("warning-light",    ThemeConfigDark.WARNING_LIGHT);
        m.put("error",            ThemeConfigDark.ERROR);
        m.put("error-hover",      ThemeConfigDark.ERROR_HOVER);
        m.put("error-active",     ThemeConfigDark.ERROR_ACTIVE);
        m.put("error-subtle",     ThemeConfigDark.ERROR_SUBTLE);
        m.put("error-light",      ThemeConfigDark.ERROR_LIGHT);
        m.put("info",             ThemeConfigDark.INFO);
        m.put("info-hover",       ThemeConfigDark.INFO_HOVER);
        m.put("info-active",      ThemeConfigDark.INFO_ACTIVE);
        m.put("info-subtle",      ThemeConfigDark.INFO_SUBTLE);
        m.put("info-light",       ThemeConfigDark.INFO_LIGHT);
        // Couleurs nommées
        m.put("purple",           ThemeConfigDark.PURPLE);
        m.put("purple-hover",     ThemeConfigDark.PURPLE_HOVER);
        m.put("purple-active",    ThemeConfigDark.PURPLE_ACTIVE);
        m.put("pink",             ThemeConfigDark.PINK);
        m.put("pink-hover",       ThemeConfigDark.PINK_HOVER);
        m.put("pink-active",      ThemeConfigDark.PINK_ACTIVE);
        m.put("teal",             ThemeConfigDark.TEAL);
        m.put("teal-hover",       ThemeConfigDark.TEAL_HOVER);
        m.put("teal-active",      ThemeConfigDark.TEAL_ACTIVE);
        m.put("cyan",             ThemeConfigDark.CYAN);
        m.put("cyan-hover",       ThemeConfigDark.CYAN_HOVER);
        m.put("cyan-active",      ThemeConfigDark.CYAN_ACTIVE);
        m.put("indigo",           ThemeConfigDark.INDIGO);
        m.put("indigo-hover",     ThemeConfigDark.INDIGO_HOVER);
        m.put("indigo-active",    ThemeConfigDark.INDIGO_ACTIVE);
        m.put("lime",             ThemeConfigDark.LIME);
        m.put("lime-hover",       ThemeConfigDark.LIME_HOVER);
        m.put("rose",             ThemeConfigDark.ROSE);
        m.put("rose-hover",       ThemeConfigDark.ROSE_HOVER);
        m.put("red",              ThemeConfigDark.RED);
        m.put("yellow",           ThemeConfigDark.YELLOW);
        m.put("blue",             ThemeConfigDark.BLUE);
        m.put("green",            ThemeConfigDark.GREEN);
        m.put("orange",           ThemeConfigDark.ORANGE);
        m.put("violet",           ThemeConfigDark.VIOLET);
        // Divers
        m.put("shadow",           ThemeConfigDark.SHADOW);
        m.put("focus-ring",       ThemeConfigDark.FOCUS_RING);
        m.put("focus-visible",    ThemeConfigDark.FOCUS_VISIBLE);
        m.put("outline",          ThemeConfigDark.OUTLINE);
        m.put("selection-bg",     ThemeConfigDark.SELECTION_BG);
        m.put("selection-text",   ThemeConfigDark.SELECTION_TEXT);
        m.put("skeleton",         ThemeConfigDark.SKELETON);
        m.put("skeleton-highlight", ThemeConfigDark.SKELETON_HIGHLIGHT);
        m.put("code-bg",          ThemeConfigDark.CODE_BG);
        m.put("code-text",        ThemeConfigDark.CODE_TEXT);
        m.put("code-border",      ThemeConfigDark.CODE_BORDER);
        // États
        m.put("disabled-bg",      ThemeConfigDark.DISABLED_BG);
        m.put("disabled-border",  ThemeConfigDark.DISABLED_BORDER);
        m.put("disabled-text",    ThemeConfigDark.DISABLED_TEXT);
        m.put("disabled-opacity", ThemeConfigDark.DISABLED_OPACITY);
        // Composants
        m.put("card-bg",          ThemeConfigDark.CARD_BG);
        m.put("card-border",      ThemeConfigDark.CARD_BORDER);
        m.put("card-hover",       ThemeConfigDark.CARD_HOVER);
        m.put("card-header-bg",   ThemeConfigDark.CARD_HEADER_BG);
        m.put("input-bg",         ThemeConfigDark.INPUT_BG);
        m.put("input-border",     ThemeConfigDark.INPUT_BORDER);
        m.put("input-border-focus", ThemeConfigDark.INPUT_BORDER_FOCUS);
        m.put("input-placeholder", ThemeConfigDark.INPUT_PLACEHOLDER);
        m.put("input-text",       ThemeConfigDark.INPUT_TEXT);
        m.put("input-disabled-bg", ThemeConfigDark.INPUT_DISABLED_BG);
        m.put("table-header-bg",  ThemeConfigDark.TABLE_HEADER_BG);
        m.put("table-row-hover",  ThemeConfigDark.TABLE_ROW_HOVER);
        m.put("table-striped-bg", ThemeConfigDark.TABLE_STRIPED_BG);
        m.put("table-border",     ThemeConfigDark.TABLE_BORDER);
        m.put("sidebar-bg",       ThemeConfigDark.SIDEBAR_BG);
        m.put("sidebar-text",     ThemeConfigDark.SIDEBAR_TEXT);
        m.put("sidebar-hover",    ThemeConfigDark.SIDEBAR_HOVER);
        m.put("sidebar-active",   ThemeConfigDark.SIDEBAR_ACTIVE);
        m.put("sidebar-border",   ThemeConfigDark.SIDEBAR_BORDER);
        m.put("header-bg",        ThemeConfigDark.HEADER_BG);
        m.put("header-text",      ThemeConfigDark.HEADER_TEXT);
        m.put("header-border",    ThemeConfigDark.HEADER_BORDER);
        m.put("footer-bg",        ThemeConfigDark.FOOTER_BG);
        m.put("footer-text",      ThemeConfigDark.FOOTER_TEXT);
        m.put("modal-bg",         ThemeConfigDark.MODAL_BG);
        m.put("modal-overlay",    ThemeConfigDark.MODAL_OVERLAY);
        m.put("modal-border",     ThemeConfigDark.MODAL_BORDER);
        m.put("dropdown-bg",      ThemeConfigDark.DROPDOWN_BG);
        m.put("dropdown-border",  ThemeConfigDark.DROPDOWN_BORDER);
        m.put("dropdown-hover",   ThemeConfigDark.DROPDOWN_HOVER);
        m.put("tooltip-bg",       ThemeConfigDark.TOOLTIP_BG);
        m.put("tooltip-text",     ThemeConfigDark.TOOLTIP_TEXT);
        m.put("tooltip-border",   ThemeConfigDark.TOOLTIP_BORDER);
        m.put("toast-bg",         ThemeConfigDark.TOAST_BG);
        m.put("toast-text",       ThemeConfigDark.TOAST_TEXT);
        m.put("alert-info-bg",    ThemeConfigDark.ALERT_INFO_BG);
        m.put("alert-info-border", ThemeConfigDark.ALERT_INFO_BORDER);
        m.put("alert-info-text",  ThemeConfigDark.ALERT_INFO_TEXT);
        m.put("alert-success-bg", ThemeConfigDark.ALERT_SUCCESS_BG);
        m.put("alert-success-border", ThemeConfigDark.ALERT_SUCCESS_BORDER);
        m.put("alert-success-text", ThemeConfigDark.ALERT_SUCCESS_TEXT);
        m.put("alert-warning-bg", ThemeConfigDark.ALERT_WARNING_BG);
        m.put("alert-warning-border", ThemeConfigDark.ALERT_WARNING_BORDER);
        m.put("alert-warning-text", ThemeConfigDark.ALERT_WARNING_TEXT);
        m.put("alert-error-bg",   ThemeConfigDark.ALERT_ERROR_BG);
        m.put("alert-error-border", ThemeConfigDark.ALERT_ERROR_BORDER);
        m.put("alert-error-text", ThemeConfigDark.ALERT_ERROR_TEXT);
        m.put("badge-bg",         ThemeConfigDark.BADGE_BG);
        m.put("badge-text",       ThemeConfigDark.BADGE_TEXT);
        m.put("kbd-bg",           ThemeConfigDark.KBD_BG);
        m.put("kbd-text",         ThemeConfigDark.KBD_TEXT);
        m.put("mark-bg",          ThemeConfigDark.MARK_BG);
        m.put("mark-text",        ThemeConfigDark.MARK_TEXT);
        // Utilitaires
        m.put("white",            ThemeConfigDark.WHITE);
        m.put("black",            ThemeConfigDark.BLACK);
        m.put("transparent",      ThemeConfigDark.TRANSPARENT);
        // Échelles
        m.put("gray-50",          ThemeConfigDark.GRAY_50);
        m.put("gray-100",         ThemeConfigDark.GRAY_100);
        m.put("gray-200",         ThemeConfigDark.GRAY_200);
        m.put("gray-300",         ThemeConfigDark.GRAY_300);
        m.put("gray-400",         ThemeConfigDark.GRAY_400);
        m.put("gray-500",         ThemeConfigDark.GRAY_500);
        m.put("gray-600",         ThemeConfigDark.GRAY_600);
        m.put("gray-700",         ThemeConfigDark.GRAY_700);
        m.put("gray-800",         ThemeConfigDark.GRAY_800);
        m.put("gray-900",         ThemeConfigDark.GRAY_900);
        m.put("slate-50",         ThemeConfigDark.SLATE_50);
        m.put("slate-100",        ThemeConfigDark.SLATE_100);
        m.put("slate-200",        ThemeConfigDark.SLATE_200);
        m.put("slate-300",        ThemeConfigDark.SLATE_300);
        m.put("slate-400",        ThemeConfigDark.SLATE_400);
        m.put("slate-500",        ThemeConfigDark.SLATE_500);
        m.put("slate-600",        ThemeConfigDark.SLATE_600);
        m.put("slate-700",        ThemeConfigDark.SLATE_700);
        m.put("slate-800",        ThemeConfigDark.SLATE_800);
        m.put("slate-900",        ThemeConfigDark.SLATE_900);
        // Graphiques
        m.put("chart-1",          ThemeConfigDark.CHART_1);
        m.put("chart-2",          ThemeConfigDark.CHART_2);
        m.put("chart-3",          ThemeConfigDark.CHART_3);
        m.put("chart-4",          ThemeConfigDark.CHART_4);
        m.put("chart-5",          ThemeConfigDark.CHART_5);
        m.put("chart-6",          ThemeConfigDark.CHART_6);
        m.put("chart-7",          ThemeConfigDark.CHART_7);
        m.put("chart-8",          ThemeConfigDark.CHART_8);
        // Données
        m.put("data-positive",    ThemeConfigDark.DATA_POSITIVE);
        m.put("data-negative",    ThemeConfigDark.DATA_NEGATIVE);
        m.put("data-neutral",     ThemeConfigDark.DATA_NEUTRAL);
        // Scrollbar
        m.put("scrollbar-track",  ThemeConfigDark.SCROLLBAR_TRACK);
        m.put("scrollbar-thumb",  ThemeConfigDark.SCROLLBAR_THUMB);
        m.put("scrollbar-thumb-hover", ThemeConfigDark.SCROLLBAR_THUMB_HOVER);
        return Collections.unmodifiableMap(m);
    }

    // ============================================================
    // Instance
    // ============================================================
    private Mode mode;
    private final Map<String, String> overrides = new LinkedHashMap<>();

    public ThemeConfig() { this(Mode.LIGHT); }

    public ThemeConfig(Mode mode) {
        this.mode = (mode != null) ? mode : Mode.LIGHT;
    }

    public Mode getMode() { return mode; }

    public void setMode(Mode mode) {
        this.mode = (mode != null) ? mode : Mode.LIGHT;
    }

    public Mode toggle() {
        mode = (mode == Mode.LIGHT) ? Mode.DARK : Mode.LIGHT;
        return mode;
    }

    // ============================================================
    // Accès aux couleurs
    // ============================================================
    public String get(String name) {
        Objects.requireNonNull(name, "name");
        if ("selection".equals(name)) name = "selection-bg";
        String v = overrides.get(name);
        return (v != null) ? v : defaultFor(name);
    }

    public ThemeConfig set(String name, String value) {
        Objects.requireNonNull(name, "name");
        if ("selection".equals(name)) name = "selection-bg";
        if (value == null || value.isBlank()) {
            overrides.remove(name);
        } else {
            overrides.put(name, value.trim());
        }
        return this;
    }

    public ThemeConfig setAll(Map<String, String> values) {
        if (values == null) return this;
        values.forEach(this::set);
        return this;
    }

    public ThemeConfig reset() {
        overrides.clear();
        return this;
    }

    public boolean isOverridden(String name) {
        return overrides.containsKey(name);
    }

    public Map<String, String> getOverrides() {
        return Collections.unmodifiableMap(overrides);
    }

    public Map<String, String> getColors() {
        Map<String, String> base = (mode == Mode.DARK) ? DARK_COLORS : LIGHT_COLORS;
        Map<String, String> c = new LinkedHashMap<>(base.size() + overrides.size());
        for (String key : base.keySet()) {
            c.put(key, get(key));
        }
        for (Map.Entry<String, String> e : overrides.entrySet()) {
            c.putIfAbsent(e.getKey(), e.getValue());
        }
        return c;
    }

    private String defaultFor(String name) {
        Map<String, String> map = (mode == Mode.DARK) ? DARK_COLORS : LIGHT_COLORS;
        String v = map.get(name);
        if (v == null) {
            throw new IllegalArgumentException("Couleur inconnue : " + name);
        }
        return v;
    }

    // ============================================================
    // Helpers statiques
    // ============================================================
    public static boolean couleurExiste(String name) {
        if ("selection".equals(name)) return true;
        return LIGHT_COLORS.containsKey(name) || DARK_COLORS.containsKey(name);
    }

    public static Set<String> nomsDeCouleurs() {
        return LIGHT_COLORS.keySet();
    }

    // ============================================================
    // Export ThemeDefined
    // ============================================================
    public ThemeDefined toThemeDefined() {
        ThemeDefined td = new ThemeDefined();
        td.setPrimaire(get("primary"));
        td.setAccent(get("accent"));
        td.setDanger(get("error"));
        td.setMode(getMode() != null ? getMode() : ThemeConfig.Mode.LIGHT);
        return td;
    }

    public String toCss() {
        StringBuilder sb = new StringBuilder(":root {\n");
        getColors().forEach((name, value) ->
                sb.append("  --color-").append(name).append(": ").append(value).append(";\n"));
        return sb.append("}\n").toString();
    }

    public static ThemeConfig fromMap(Map<String, String> values, Mode mode) {
        ThemeConfig t = new ThemeConfig(mode);
        t.setAll(values);
        return t;
    }

    public static Map<String, String> palettePourListes() {
        Map<String, String> p = new LinkedHashMap<>();

        // ================= ROUGES =================
        p.put("Rouge pur",         "#ff0000");
        p.put("Rouge vif",         "#ff1744");
        p.put("Rouge",             "#f44336");
        p.put("Rouge corail",      "#ff6b6b");
        p.put("Rouge tomate",      "#e53935");
        p.put("Rouge cerise",      "#d32f2f");
        p.put("Rouge rubis",       "#c62828");
        p.put("Rouge bordeaux",    "#8b0000");
        p.put("Rouge sang",        "#b71c1c");
        p.put("Rouge foncé",       "#7f0000");
        p.put("Rouge carmin",      "#960018");
        p.put("Rouge écarlate",    "#ff2400");
        p.put("Rouge vermillon",   "#e34234");
        p.put("Rouge brique",      "#b22222");
        p.put("Rouge indien",      "#cd5c5c");
        p.put("Rouge latérite",    "#a52a2a");
        p.put("Rouge institutionnel", "#dc2626");
        p.put("Rouge institutionnel foncé", "#b91c1c");
        p.put("Rouge institutionnel clair", "#ef4444");

        // ================= ROSES =================
        p.put("Rose bonbon",       "#ff4081");
        p.put("Rose vif",          "#e91e63");
        p.put("Rose",              "#f06292");
        p.put("Rose clair",        "#f48fb1");
        p.put("Rose pâle",         "#f8bbd0");
        p.put("Rose dragée",       "#ffb6c1");
        p.put("Rose saumon",       "#fa8072");
        p.put("Rose framboise",    "#c2185b");
        p.put("Rose fuchsia",      "#ff77aa");
        p.put("Rose pastel",       "#ffd1dc");
        p.put("Rose poudré",       "#e8b4b8");
        p.put("Rose thé",          "#f4c2c2");

        // ================= ORANGES =================
        p.put("Orange",            "#ff9800");
        p.put("Orange feu",        "#ff6d00");
        p.put("Orange vif",        "#ff5722");
        p.put("Orange foncé",      "#e65100");
        p.put("Orange mandarine",  "#ff8c00");
        p.put("Orange citrouille", "#d35400");
        p.put("Orange pêche",      "#ffb07c");
        p.put("Orange saumon",     "#ff8c69");
        p.put("Orange ambré",      "#ff8f00");
        p.put("Orange brûlé",      "#cc5500");
        p.put("Orange abricot",    "#fbceb1");
        p.put("Orange papaye",     "#ffefd5");

        // ================= JAUNES =================
        p.put("Jaune",             "#ffeb3b");
        p.put("Jaune soleil",      "#ffea00");
        p.put("Jaune citron",      "#fff44f");
        p.put("Jaune or",          "#ffd700");
        p.put("Jaune ambré",       "#ffab00");
        p.put("Jaune moutarde",    "#ffc107");
        p.put("Jaune pâle",        "#fff9c4");
        p.put("Jaune doré",        "#ffc300");
        p.put("Jaune canari",      "#ffff99");
        p.put("Jaune safran",      "#f4c430");
        p.put("Jaune blé",         "#f5deb3");
        p.put("Jaune beurre",      "#fff5b1");
        p.put("Jaune institutionnel", "#eab308");
        p.put("Jaune institutionnel clair", "#fde047");
        p.put("Jaune institutionnel foncé", "#a16207");
        p.put("Or DGB foncé",       ThemeConfigLight.INSTITUTIONAL_GOLD_600);
        p.put("Or DGB",             ThemeConfigLight.INSTITUTIONAL_GOLD_500);
        p.put("Or DGB clair",       ThemeConfigLight.INSTITUTIONAL_GOLD_400);
        p.put("Or DGB pâle",        ThemeConfigLight.INSTITUTIONAL_GOLD_100);

        // ================= VERTS =================
        p.put("Vert",              "#4caf50");
        p.put("Vert lime",         "#8bc34a");
        p.put("Vert néon",         "#76ff03");
        p.put("Vert vif",          "#00c853");
        p.put("Vert foncé",        "#004d40");
        p.put("Vert forêt",        "#228b22");
        p.put("Vert émeraude",     "#2ecc71");
        p.put("Vert menthe",       "#98ff98");
        p.put("Vert olive",        "#808000");
        p.put("Vert pomme",        "#aed581");
        p.put("Vert jade",         "#00a86b");
        p.put("Vert sapin",        "#2d6a4f");
        p.put("Vert mousse",       "#8fbc8f");
        p.put("Vert gazon",        "#7cb342");
        p.put("Vert pastel",       "#c8e6c9");
        p.put("Vert kaki",         "#6b8e23");
        p.put("Vert poireau",      "#7cb342");
        p.put("Vert basilic",      "#579e2f");

        // ================= TEALS / TURQUOISE =================
        p.put("Teal",              "#009688");
        p.put("Sarcelle",          "#008080");
        p.put("Turquoise",         "#00bcd4");
        p.put("Turquoise clair",   "#4dd0e1");
        p.put("Turquoise pastel",  "#b2ebf2");
        p.put("Aigue-marine",      "#7fffd4");

        // ================= CYANS =================
        p.put("Cyan",              "#00bcd4");
        p.put("Cyan néon",         "#00e5ff");
        p.put("Cyan clair",        "#80deea");
        p.put("Bleu cyan",         "#00acc1");
        p.put("Cyan foncé",        "#0097a7");

        // ================= BLEUS =================
        p.put("Bleu",              "#2196f3");
        p.put("Bleu électrique",   "#0051ff");
        p.put("Bleu roi",          "#2979ff");
        p.put("Bleu ciel",         "#00b0ff");
        p.put("Bleu marine",       "#1a237e");
        p.put("Bleu nuit",         "#0d1b2a");
        p.put("Bleu azur",         "#007fff");
        p.put("Bleu océan",        "#006994");
        p.put("Bleu acier",        "#4682b4");
        p.put("Bleu pastel",       "#bbdefb");
        p.put("Bleu pétrole",      "#1e3a8a");
        p.put("Bleu cobalt",       "#0047ab");
        p.put("Bleu saphir",       "#0f52ba");
        p.put("Bleu clair",        "#64b5f6");
        p.put("Bleu outremer",     "#3f00ff");
        p.put("Bleu canard",       "#005f73");
        p.put("Bleu ardoise",      "#5b7c99");
        p.put("Bleu poudre",       "#b0c4de");
        p.put("Bleu institutionnel", "#1e40af");
        p.put("Bleu institutionnel foncé", "#1e3a8a");
        p.put("Bleu institutionnel profond", "#172554");
        p.put("Bleu institutionnel clair", "#3b82f6");
        p.put("Bleu institutionnel 600", "#2563eb");
        p.put("Bleu institutionnel 700", "#1d4ed8");
        p.put("Bleu institutionnel pâle", "#dbeafe");
        p.put("Bleu institutionnel très pâle", "#eff6ff");
        p.put("Bleu marine DGB 950", ThemeConfigLight.INSTITUTIONAL_NAVY_950);
        p.put("Bleu marine DGB 900", ThemeConfigLight.INSTITUTIONAL_NAVY_900);
        p.put("Bleu marine DGB 800", ThemeConfigLight.INSTITUTIONAL_NAVY_800);
        p.put("Bleu marine DGB 700", ThemeConfigLight.INSTITUTIONAL_NAVY_700);
        p.put("Bleu marine DGB 600", ThemeConfigLight.INSTITUTIONAL_NAVY_600);
        p.put("Bleu marine DGB 100", ThemeConfigLight.INSTITUTIONAL_NAVY_100);
        p.put("Bleu marine DGB 50",  ThemeConfigLight.INSTITUTIONAL_NAVY_50);

        // ================= INDIGOS / VIOLETS =================
        p.put("Indigo",            "#3f51b5");
        p.put("Indigo foncé",      "#283593");
        p.put("Violet",            "#9c27b0");
        p.put("Violet vif",        "#aa00ff");
        p.put("Violet intense",    "#9c27b0");
        p.put("Violet foncé",      "#4a148c");
        p.put("Violet lavande",    "#b57edc");
        p.put("Violet pourpre",    "#800080");
        p.put("Violet mauve",      "#e0b0ff");
        p.put("Violet prune",      "#8e4585");
        p.put("Violet améthyste",  "#9966cc");
        p.put("Violet pastel",     "#d1c4e9");
        p.put("Lavande",           "#e6e6fa");
        p.put("Lilas",             "#c8a2c8");
        p.put("Mauve",             "#e0b0ff");
        p.put("Pourpre",           "#800080");

        // ================= MAGENTAS / FUCHSIAS =================
        p.put("Magenta",           "#ff00ff");
        p.put("Magenta vif",       "#ff1493");
        p.put("Fuchsia",           "#ff00aa");
        p.put("Fuchsia clair",     "#ff77ff");
        p.put("Magenta foncé",     "#aa00aa");

        // ================= BRUNS / BEIGES =================
        p.put("Marron",            "#795548");
        p.put("Marron clair",      "#a1887f");
        p.put("Marron foncé",      "#3e2723");
        p.put("Brun",              "#8d6e63");
        p.put("Beige",             "#f5f5dc");
        p.put("Beige clair",       "#faf0e6");
        p.put("Sable",             "#c2b280");
        p.put("Taupe",             "#483c32");
        p.put("Camel",             "#c19a6b");
        p.put("Chocolat",          "#d2691e");
        p.put("Cuir",              "#a0522d");
        p.put("Moka",              "#3e2723");

        // ================= GRIS =================
        p.put("Gris",              "#475569");
        p.put("Gris clair",        "#cbd5e1");
        p.put("Gris foncé",        "#1e293b");
        p.put("Gris perle",        "#eae0c8");
        p.put("Gris ardoise",      "#708090");
        p.put("Gris anthracite",   "#36454f");
        p.put("Gris argenté",      "#c0c0c0");
        p.put("Gris platine",      "#e5e4e2");
        p.put("Gris cendré",       "#b2beb5");
        p.put("Gris tourterelle",  "#a4a4a4");
        p.put("Gris acier",        "#71797e");
        p.put("Gris carbone",      "#2c2c2c");
        p.put("Gris fumée",        "#6b7280");
        p.put("Gris brume",        "#d1d5db");

        // ================= NEUTRES =================
        p.put("Noir",              "#000000");
        p.put("Blanc",             "#ffffff");
        p.put("Blanc cassé",       "#fefefe");
        p.put("Ivoire",            "#fffff0");
        p.put("Crème",             "#fffdd0");
        p.put("Blanc neige",       "#fffafa");
        p.put("Gris très clair",   "#f8fafc");
        p.put("Gris très foncé",   "#0f172a");

        // ================= PASTELS =================
        p.put("Rose pastel",       "#ffd1dc");
        p.put("Pêche pastel",      "#ffdab9");
        p.put("Jaune pastel",      "#fffacd");
        p.put("Vert pastel",       "#c8e6c9");
        p.put("Menthe pastel",     "#b2dfdb");
        p.put("Bleu pastel",       "#bbdefb");
        p.put("Lavande pastel",    "#e6e6fa");
        p.put("Lilas pastel",      "#dcd0ff");
        p.put("Corail pastel",     "#f88379");
        p.put("Turquoise pastel",  "#b2ebf2");
        p.put("Saumon pastel",     "#ffccb4");
        p.put("Mauve pastel",      "#e8d5e8");

        // ================= NÉON / VIVES =================
        p.put("Rouge néon",        "#ff073a");
        p.put("Orange néon",       "#ff6700");
        p.put("Jaune néon",        "#fff01f");
        p.put("Vert néon",         "#39ff14");
        p.put("Cyan néon",         "#00fff7");
        p.put("Bleu néon",         "#1f51ff");
        p.put("Violet néon",       "#bc13fe");
        p.put("Rose néon",         "#ff10f0");
        p.put("Magenta néon",      "#f000ff");
        p.put("Turquoise néon",    "#00fff0");

        // ================= MÉTALLIQUES =================
        p.put("Or",                "#d4af37");
        p.put("Or rose",           "#b76e79");
        p.put("Argent",            "#c0c0c0");
        p.put("Bronze",            "#cd7f32");
        p.put("Cuivre",            "#b87333");
        p.put("Platine",           "#e5e4e2");
        p.put("Chrome",            "#dbe4eb");
        p.put("Titane",            "#878681");

        // ================= COULEURS DE PEAU =================
        p.put("Peau très claire",  "#ffe0bd");
        p.put("Peau claire",       "#f5cba7");
        p.put("Peau mate",         "#e0ac69");
        p.put("Peau bronzée",      "#c68642");
        p.put("Peau foncée",       "#8d5524");

        return p;
    }

    public static boolean estCouleurDePalette(String hex) {
        if (hex == null) return false;
        return palettePourListes().containsValue(hex);
    }

    public static String eclaircir(String hex, double ratio) {
        int[] rgb = parseRgb(hex);
        int r = (int) Math.round(rgb[0] + (255 - rgb[0]) * ratio);
        int g = (int) Math.round(rgb[1] + (255 - rgb[1]) * ratio);
        int b = (int) Math.round(rgb[2] + (255 - rgb[2]) * ratio);
        return toHex(r, g, b);
    }

    public static String assombrir(String hex, double ratio) {
        int[] rgb = parseRgb(hex);
        int r = (int) Math.round(rgb[0] * (1 - ratio));
        int g = (int) Math.round(rgb[1] * (1 - ratio));
        int b = (int) Math.round(rgb[2] * (1 - ratio));
        return toHex(r, g, b);
    }

    public static String rgb(String hex) {
        int[] rgb = parseRgb(hex);
        return rgb[0] + "," + rgb[1] + "," + rgb[2];
    }

    private static int[] parseRgb(String hex) {
        if (hex == null || !hex.matches("^#[0-9a-fA-F]{6}$")) {
            return new int[]{ 0, 0, 0 };
        }
        int r = Integer.parseInt(hex.substring(1, 3), 16);
        int g = Integer.parseInt(hex.substring(3, 5), 16);
        int b = Integer.parseInt(hex.substring(5, 7), 16);
        return new int[]{ r, g, b };
    }

    private static String toHex(int r, int g, int b) {
        return String.format("#%02x%02x%02x",
                Math.max(0, Math.min(255, r)),
                Math.max(0, Math.min(255, g)),
                Math.max(0, Math.min(255, b)));
    }

    @Override
    public String toString() {
        return "ThemeConfig{mode=" + mode + ", overrides=" + overrides + '}';
    }
}