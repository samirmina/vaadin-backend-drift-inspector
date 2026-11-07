package com.example.frontend.layout;

import com.example.frontend.view.UserListView;
import com.example.frontend.view.ProductListView;
import com.example.frontend.view.OrderListView;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.theme.lumo.LumoUtility;

@AnonymousAllowed
public class MainLayout extends AppLayout {
    
    public MainLayout() {
        createHeader();
        createDrawer();
    }
    
    private void createHeader() {
        H1 logo = new H1("Admin Portal");
        logo.addClassNames(LumoUtility.FontSize.LARGE, LumoUtility.Margin.NONE);
        
        HorizontalLayout header = new HorizontalLayout(new DrawerToggle(), logo);
        header.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);
        header.expand(logo);
        header.setWidthFull();
        header.addClassNames(LumoUtility.Padding.Horizontal.MEDIUM);
        
        addToNavbar(header);
    }
    
    private void createDrawer() {
        VerticalLayout drawerContent = new VerticalLayout();
        drawerContent.setPadding(true);
        drawerContent.setSpacing(true);
        drawerContent.setSizeFull();
        
        RouterLink usersLink = new RouterLink("Users", UserListView.class);
        RouterLink productsLink = new RouterLink("Products", ProductListView.class);
        RouterLink ordersLink = new RouterLink("Orders", OrderListView.class);
        
        drawerContent.add(usersLink, productsLink, ordersLink);
        addToDrawer(drawerContent);
    }
}
