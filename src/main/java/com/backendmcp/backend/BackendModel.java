package com.backendmcp.backend;

import java.util.List;
import java.util.Map;

public record BackendModel(
    List<ControllerEndpoint> endpoints,
    List<ServiceMethod> serviceMethods,
    List<RepositoryMethod> repositoryMethods,
    List<EntityField> entityFields,
    List<DtoDefinition> dtos,
    List<EnumDefinition> enums,
    Map<String, String> serviceToClassMap
) {}
