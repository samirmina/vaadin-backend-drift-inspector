package com.backendmcp.vaadin;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class NavigationReport {
    @JsonProperty("pages")
    private final List<PageNavigationInfo> pages;

    public NavigationReport(List<PageNavigationInfo> pages) {
        this.pages = pages;
    }

    public List<PageNavigationInfo> getPages() {
        return pages;
    }

    public int getTotalPages() {
        return pages.size();
    }

    public long getPagesWithNavigation() {
        return pages.stream().filter(p -> !p.getNavigationComponents().isEmpty()).count();
    }

    public long getPagesWithProfessionalLayout() {
        return pages.stream().filter(PageNavigationInfo::hasProfessionalLayout).count();
    }

    public long getPagesWithResponsiveLayout() {
        return pages.stream().filter(PageNavigationInfo::hasResponsiveLayout).count();
    }

    public long getPagesWithTheming() {
        return pages.stream().filter(PageNavigationInfo::hasTheming).count();
    }

    public int getTotalInteractiveElements() {
        return pages.stream().mapToInt(p -> p.getInteractiveElements().size()).sum();
    }

    public int getTotalNavigationComponents() {
        return pages.stream().mapToInt(p -> p.getNavigationComponents().size()).sum();
    }
}
