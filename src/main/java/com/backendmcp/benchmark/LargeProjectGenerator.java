package com.backendmcp.benchmark;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

public class LargeProjectGenerator {

    private static final String[] ENTITY_TEMPLATES = {
        "User", "Order", "Product", "Category", "Customer", "Invoice", "Payment", 
        "Shipment", "Review", "Cart", "Wishlist", "Address", "Notification", "Setting"
    };

    private static final String[] SERVICE_TEMPLATES = {
        "UserService", "OrderService", "ProductService", "CategoryService", 
        "CustomerService", "InvoiceService", "PaymentService", "ShipmentService",
        "ReviewService", "CartService", "WishlistService", "AddressService",
        "NotificationService", "SettingService"
    };

    private static final String[] CONTROLLER_TEMPLATES = {
        "UserController", "OrderController", "ProductController", "CategoryController",
        "CustomerController", "InvoiceController", "PaymentController", "ShipmentController",
        "ReviewController", "CartController", "WishlistController", "AddressController",
        "NotificationController", "SettingController"
    };

    private static final String[] DTO_TEMPLATES = {
        "UserDTO", "OrderDTO", "ProductDTO", "CategoryDTO", "CustomerDTO",
        "InvoiceDTO", "PaymentDTO", "ShipmentDTO", "ReviewDTO", "CartDTO",
        "WishlistDTO", "AddressDTO", "NotificationDTO", "SettingDTO"
    };

    private static final String[] VIEW_TEMPLATES = {
        "UserListView", "UserFormView", "UserDetailView", "OrderListView", "OrderFormView",
        "ProductListView", "ProductFormView", "CategoryListView", "CategoryFormView",
        "CustomerListView", "CustomerFormView", "DashboardView", "SettingsView",
        "ProfileView", "ReportView", "AnalyticsView", "AdminView", "LoginView"
    };

    private static final Random random = new Random(42);

    public static void generate(Path outputDir, int numEntities, int numServices, 
                                int numControllers, int numDTOs, int numViews) throws IOException {
        
        Path backendDir = outputDir.resolve("backend");
        Path vaadinDir = outputDir.resolve("vaadin");
        
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));
        
        // Generate entities
        for (int i = 0; i < numEntities; i++) {
            String name = ENTITY_TEMPLATES[i % ENTITY_TEMPLATES.length] + (i > ENTITY_TEMPLATES.length - 1 ? i : "");
            Files.writeString(backendDir.resolve("com/example/entity/" + name + ".java"), generateEntity(name));
        }
        
        // Generate services
        for (int i = 0; i < numServices; i++) {
            String name = SERVICE_TEMPLATES[i % SERVICE_TEMPLATES.length] + (i > SERVICE_TEMPLATES.length - 1 ? i : "");
            Files.writeString(backendDir.resolve("com/example/service/" + name + ".java"), generateService(name));
        }
        
        // Generate controllers
        for (int i = 0; i < numControllers; i++) {
            String name = CONTROLLER_TEMPLATES[i % CONTROLLER_TEMPLATES.length] + (i > CONTROLLER_TEMPLATES.length - 1 ? i : "");
            Files.writeString(backendDir.resolve("com/example/controller/" + name + ".java"), generateController(name));
        }
        
        // Generate DTOs
        for (int i = 0; i < numDTOs; i++) {
            String name = DTO_TEMPLATES[i % DTO_TEMPLATES.length] + (i > DTO_TEMPLATES.length - 1 ? i : "");
            Files.writeString(backendDir.resolve("com/example/dto/" + name + ".java"), generateDTO(name));
        }
        
        // Generate Vaadin views
        for (int i = 0; i < numViews; i++) {
            String name = VIEW_TEMPLATES[i % VIEW_TEMPLATES.length] + (i > VIEW_TEMPLATES.length - 1 ? i : "");
            Files.writeString(vaadinDir.resolve("com/example/view/" + name + ".java"), generateView(name));
        }
        
        System.out.println("Generated: " + numEntities + " entities, " + numServices + " services, " 
            + numControllers + " controllers, " + numDTOs + " DTOs, " + numViews + " views");
    }

    private static String generateEntity(String name) {
        int fieldCount = 3 + random.nextInt(5);
        StringBuilder sb = new StringBuilder();
        sb.append("package com.example.entity;\n\n");
        sb.append("import jakarta.persistence.*;\n");
        sb.append("import lombok.Data;\n\n");
        sb.append("@Entity\n@Data\npublic class ").append(name).append(" {\n");
        sb.append("    @Id @GeneratedValue private Long id;\n");
        
        String[] fieldTypes = {"String", "Long", "Integer", "Double", "Boolean", "LocalDateTime"};
        String[] fieldNames = {"name", "email", "code", "description", "status", "amount", "quantity", "price", "date", "active"};
        
        for (int i = 0; i < fieldCount; i++) {
            String type = fieldTypes[random.nextInt(fieldTypes.length)];
            String fieldName = fieldNames[random.nextInt(fieldNames.length)] + i;
            sb.append("    private ").append(type).append(" ").append(fieldName).append(";\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static String generateService(String name) {
        int methodCount = 4 + random.nextInt(6);
        StringBuilder sb = new StringBuilder();
        sb.append("package com.example.service;\n\n");
        sb.append("import org.springframework.stereotype.Service;\n");
        sb.append("import java.util.List;\n\n");
        sb.append("@Service\npublic class ").append(name).append(" {\n");
        
        String[] methods = {"findAll", "findById", "create", "update", "delete", "search", "count"};
        String[] returnTypes = {"List<Object>", "Object", "void", "Long", "boolean"};
        
        for (int i = 0; i < methodCount; i++) {
            String method = methods[random.nextInt(methods.length)];
            String returnType = returnTypes[random.nextInt(returnTypes.length)];
            sb.append("    public ").append(returnType).append(" ").append(method).append(i).append("() { return null; }\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static String generateController(String name) {
        int endpointCount = 3 + random.nextInt(5);
        StringBuilder sb = new StringBuilder();
        sb.append("package com.example.controller;\n\n");
        sb.append("import org.springframework.web.bind.annotation.*;\n");
        sb.append("import java.util.List;\n\n");
        sb.append("@RestController\n@RequestMapping(\"/api/").append(name.toLowerCase().replace("controller", "")).append("\")\n");
        sb.append("public class ").append(name).append(" {\n");
        
        String[] httpMethods = {"GetMapping", "PostMapping", "PutMapping", "DeleteMapping"};
        String[] paths = {"", "/{id}", "/search", "/batch"};
        
        for (int i = 0; i < endpointCount; i++) {
            String http = httpMethods[random.nextInt(httpMethods.length)];
            String path = paths[random.nextInt(paths.length)];
            sb.append("    @").append(http).append("(\"").append(path).append("\")\n");
            sb.append("    public Object endpoint").append(i).append("() { return null; }\n\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static String generateDTO(String name) {
        int fieldCount = 2 + random.nextInt(4);
        StringBuilder sb = new StringBuilder();
        sb.append("package com.example.dto;\n\n");
        sb.append("import lombok.Data;\n\n");
        sb.append("@Data\npublic class ").append(name).append(" {\n");
        
        String[] fieldTypes = {"Long", "String", "Integer", "Double", "Boolean"};
        String[] fieldNames = {"id", "name", "email", "code", "value", "count", "amount", "status"};
        
        for (int i = 0; i < fieldCount; i++) {
            String type = fieldTypes[random.nextInt(fieldTypes.length)];
            String fieldName = fieldNames[random.nextInt(fieldNames.length)] + i;
            sb.append("    private ").append(type).append(" ").append(fieldName).append(";\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static String generateView(String name) {
        StringBuilder sb = new StringBuilder();
        sb.append("package com.example.view;\n\n");
        sb.append("import com.vaadin.flow.component.grid.Grid;\n");
        sb.append("import com.vaadin.flow.data.binder.Binder;\n");
        sb.append("import com.vaadin.flow.router.Route;\n");
        sb.append("import com.vaadin.flow.component.orderedlayout.VerticalLayout;\n");
        sb.append("import com.example.dto.*;\n\n");
        
        String route = name.toLowerCase().replace("view", "").replace("list", "").replace("form", "").replace("detail", "");
        if (route.isEmpty()) route = "view";
        
        sb.append("@Route(\"").append(route).append("\")\n");
        sb.append("public class ").append(name).append(" extends VerticalLayout {\n");
        
        if (name.contains("List")) {
            String dto = DTO_TEMPLATES[random.nextInt(DTO_TEMPLATES.length)];
            sb.append("    private final Grid<").append(dto).append("> grid = new Grid<>( ").append(dto).append(".class);\n");
        }
        if (name.contains("Form") || name.contains("Detail")) {
            String dto = DTO_TEMPLATES[random.nextInt(DTO_TEMPLATES.length)];
            sb.append("    private final Binder<").append(dto).append("> binder = new Binder<>( ").append(dto).append(".class);\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    public static void main(String[] args) throws IOException {
        Path outputDir = Path.of(args.length > 0 ? args[0] : "target/benchmark-project");
        
        // Generate ~500 files total
        int perType = 100;
        generate(outputDir, perType, perType, perType, perType, perType);
    }
}
