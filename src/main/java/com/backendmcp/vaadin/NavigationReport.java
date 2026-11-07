package com.backendmcp.vaadin;

import java.util.List;

public record NavigationReport(
    List<PageNavigationInfo> pages
) {
    public int getTotalPages() { return pages.size(); }
    public int getPagesWithNavigation() { return (int) pages.stream().filter(PageNavigationInfo::hasNavigationComponents).count(); }
    public int getPagesWithProfessionalLayout() { return (int) pages.stream().filter(PageNavigationInfo::hasProfessionalLayout).count(); }
    public int getPagesWithResponsiveLayout() { return (int) pages.stream().filter(PageNavigationInfo::hasResponsiveLayout).count(); }
    public int getPagesWithTheming() { return (int) pages.stream().filter(PageNavigationInfo::hasTheming).count(); }
    public int getTotalInteractiveElements() { return pages.stream().mapToInt(PageNavigationInfo::getTotalInteractiveElements).sum(); }
    public int getTotalNavigationComponents() { return pages.stream().mapToInt(PageNavigationInfo::getTotalNavigationComponents).sum(); }
}