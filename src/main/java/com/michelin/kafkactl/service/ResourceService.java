/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.michelin.kafkactl.service;

import static com.michelin.kafkactl.model.Output.TABLE;
import static com.michelin.kafkactl.util.constant.ResourceKind.CONNECTOR;
import static com.michelin.kafkactl.util.constant.ResourceKind.CONNECT_CLUSTER;
import static com.michelin.kafkactl.util.constant.ResourceKind.CONSUMER_GROUP_RESET_OFFSET_RESPONSE;
import static com.michelin.kafkactl.util.constant.ResourceKind.DELETE_RECORDS_RESPONSE;
import static com.michelin.kafkactl.util.constant.ResourceKind.SUBJECT;
import static com.michelin.kafkactl.util.constant.ResourceKind.SUBJECT_CONFIG_STATE;
import static com.michelin.kafkactl.util.constant.ResourceKind.VAULT_RESPONSE;

import com.michelin.kafkactl.client.ClusterResourceClient;
import com.michelin.kafkactl.client.NamespacedResourceClient;
import com.michelin.kafkactl.model.ApiResource;
import com.michelin.kafkactl.model.Output;
import com.michelin.kafkactl.model.Resource;
import com.michelin.kafkactl.model.SubjectCompatibility;
import com.michelin.kafkactl.model.request.CreateApiKeyRequest;
import com.michelin.kafkactl.model.request.DeleteResourceRequest;
import io.confluent.kafka.schemaregistry.avro.AvroSchema;
import io.confluent.kafka.schemaregistry.client.rest.entities.SchemaReference;
import io.micronaut.core.annotation.ReflectiveAccess;
import io.micronaut.core.util.StringUtils;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.ParameterException;

/** Resource service. */
@Singleton
public class ResourceService {
    public static final String HEADER_RESULT = "X-Ns4kafka-Result";
    public static final String HEADER_WARNINGS = "X-Ns4kafka-Warnings";
    public static final String REFERENCES_FIELD = "references";
    public static final String SCHEMA_FIELD = "schema";
    public static final String SCHEMA_FILE_FIELD = "schemaFile";
    public static final String NAMESPACE = "Namespace";
    public static final String ROLE_BINDING = "RoleBinding";
    public static final String ACL = "AccessControlEntry";
    public static final String SCHEMA = "Schema";
    public static final String OTHER = "Other";

    @Inject
    @ReflectiveAccess
    private NamespacedResourceClient namespacedClient;

    @Inject
    @ReflectiveAccess
    private ClusterResourceClient nonNamespacedClient;

    @Inject
    @ReflectiveAccess
    private LoginService loginService;

    @Inject
    @ReflectiveAccess
    private FormatService formatService;

    @Inject
    @ReflectiveAccess
    private FileService fileService;

    @Inject
    @ReflectiveAccess
    private ApiResourcesService apiResourcesService;

    /**
     * List all resources of the given types.
     *
     * @param apiResources The resource type
     * @param namespace The namespace
     * @param search The search param to filter resources
     * @param resourceName The resource name
     * @param output The output format
     * @param commandSpec The command that triggered the action
     * @return A map of resource type and list of resources
     */
    public int list(
            List<ApiResource> apiResources,
            String namespace,
            String resourceName,
            Map<String, String> search,
            Output output,
            CommandSpec commandSpec) {
        // Get a single kind of resources
        if (apiResources.size() == 1) {
            try {
                List<Resource> resources =
                        listResourcesWithType(apiResources.getFirst(), namespace, resourceName, search);
                if (!resources.isEmpty()) {
                    formatService.displayList(resources.getFirst().getKind(), resources, output, commandSpec);
                } else {
                    formatService.displayNoResource(apiResources, search, resourceName, commandSpec);
                }
                return 0;
            } catch (HttpClientResponseException exception) {
                formatService.displayError(exception, commandSpec);
                return 1;
            }
        }

        // Get all
        int errors = apiResources.stream()
                .map(apiResource -> {
                    try {
                        List<Resource> resources = listResourcesWithType(apiResource, namespace, resourceName, null);
                        if (!resources.isEmpty()) {
                            formatService.displayList(resources.getFirst().getKind(), resources, output, commandSpec);
                        }
                        return 0;
                    } catch (HttpClientResponseException exception) {
                        formatService.displayError(exception, apiResource.getKind(), resourceName, commandSpec);
                        return 1;
                    }
                })
                .mapToInt(value -> value)
                .sum();

        return errors > 0 ? 1 : 0;
    }

    /**
     * List all resources of given type.
     *
     * @param apiResource The resource type
     * @param namespace The namespace
     * @param resourceName The resource name
     * @param search The resource search parameters mapping
     * @return A list of resources
     */
    public List<Resource> listResourcesWithType(
            ApiResource apiResource, String namespace, String resourceName, Map<String, String> search) {
        Map<String, String> queryParam = new HashMap<>();
        if (search != null) {
            queryParam.putAll(search);
        }
        queryParam.put("name", resourceName);

        return apiResource.isNamespaced()
                ? namespacedClient.list(namespace, apiResource.getPath(), resourceName, loginService.getAuthorization())
                : nonNamespacedClient.list(loginService.getAuthorization(), apiResource.getPath(), queryParam);
    }

    /**
     * Get a resource by type and exact name.
     *
     * @param apiResource The resource type
     * @param namespace The namespace
     * @param resourceName The resource name
     * @return The resource, or null if not found
     */
    public @Nullable Resource getSingleResourceWithType(
            ApiResource apiResource, String namespace, String resourceName) {
        List<Resource> resources = listResourcesWithType(apiResource, namespace, resourceName, null);
        if (resources == null) {
            return null;
        }

        return resources.stream()
                .filter(resource -> resourceName.equals(resource.getMetadata().getName()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Apply a given resource.
     *
     * @param apiResource The resource type
     * @param namespace The namespace
     * @param resource The resource
     * @param dryRun Is dry run mode or not?
     * @param commandSpec The command that triggered the action
     * @return An HTTP response
     */
    public HttpResponse<Resource> apply(
            ApiResource apiResource, String namespace, Resource resource, boolean dryRun, CommandSpec commandSpec) {
        try {
            HttpResponse<Resource> response = apiResource.isNamespaced()
                    ? namespacedClient.apply(
                            namespace, apiResource.getPath(), loginService.getAuthorization(), resource, dryRun)
                    : nonNamespacedClient.apply(
                            loginService.getAuthorization(), apiResource.getPath(), resource, dryRun);

            String headerWarning = response.header(HEADER_WARNINGS);
            if (StringUtils.isNotEmpty(headerWarning)) {
                List<String> warnings = Arrays.asList(headerWarning.split(", "));
                commandSpec
                        .commandLine()
                        .getOut()
                        .println(formatService.prettifyKind(response.body().getKind())
                                + " \"" + response.body().getMetadata().getName() + "\""
                                + (response.header(HEADER_RESULT) != null ? " " + response.header(HEADER_RESULT) : "")
                                + " with " + warnings.size() + (warnings.size() > 1 ? " warnings:" : " warning:"));
                warnings.forEach(warning -> commandSpec.commandLine().getOut().println("- " + warning));
            } else {
                commandSpec
                        .commandLine()
                        .getOut()
                        .println(formatService.prettifyKind(response.body().getKind())
                                + " \"" + response.body().getMetadata().getName() + "\""
                                + (response.header(HEADER_RESULT) != null ? " " + response.header(HEADER_RESULT) : "")
                                + ".");
            }

            return response;
        } catch (HttpClientResponseException e) {
            formatService.displayError(
                    e, resource.getKind(), resource.getMetadata().getName(), commandSpec);
            return null;
        }
    }

    /**
     * Delete a given resource.
     *
     * @param apiResource The resource type
     * @param request The delete resource request
     * @param commandSpec The command that triggered the action
     * @return true if deletion succeeded, false otherwise
     */
    public boolean delete(ApiResource apiResource, DeleteResourceRequest request, CommandSpec commandSpec) {
        try {
            DeleteResourceRequest authorizedRequest = request.withToken(loginService.getAuthorization());
            HttpResponse<List<Resource>> response = apiResource.isNamespaced()
                    ? namespacedClient.delete(authorizedRequest)
                    : nonNamespacedClient.delete(
                            loginService.getAuthorization(), apiResource.getPath(), request.name(), request.dryrun());

            // Micronaut does not throw exception on 404, so produce a 404 manually
            if (response.getStatus().equals(HttpStatus.NOT_FOUND)) {
                throw new HttpClientResponseException(response.reason(), response);
            }

            List<String> resourceNames = response.body().stream()
                    .map(deletionResponse -> deletionResponse.getMetadata().getName())
                    .toList();

            resourceNames.forEach(resourceName -> commandSpec
                    .commandLine()
                    .getOut()
                    .println(formatService.prettifyKind(apiResource.getKind()) + " \"" + resourceName + "\""
                            + (request.version() != null ? " version " + request.version() : "") + " deleted."));

            return true;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, apiResource.getKind(), request.name(), commandSpec);
            return false;
        }
    }

    /**
     * Import all resources of given types.
     *
     * @param apiResources The resource types
     * @param namespace The namespace
     * @param dryRun Is dry run mode or not?
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeed, 1 otherwise
     */
    public int importAll(
            List<ApiResource> apiResources, String namespace, String name, boolean dryRun, CommandSpec commandSpec) {
        int errors = apiResources.stream()
                .map(apiResource -> {
                    try {
                        List<Resource> resources = namespacedClient.importResources(
                                namespace, apiResource.getPath(), loginService.getAuthorization(), name, dryRun);
                        if (!resources.isEmpty()) {
                            formatService.displayList(apiResource.getKind(), resources, TABLE, commandSpec);
                        } else {
                            commandSpec
                                    .commandLine()
                                    .getOut()
                                    .println("No " + apiResource.getKind().toLowerCase() + " to import.");
                        }
                        return 0;
                    } catch (HttpClientResponseException e) {
                        formatService.displayError(e, commandSpec);
                        return 1;
                    }
                })
                .mapToInt(value -> value)
                .sum();

        return errors > 0 ? 1 : 0;
    }

    /**
     * Delete records for a given topic.
     *
     * @param namespace The namespace
     * @param topic The topic to delete records
     * @param dryRun Is dry run mode or not?
     * @param commandSpec The command that triggered the action
     * @return The deleted records response
     */
    public int deleteRecords(String namespace, String topic, boolean dryRun, CommandSpec commandSpec) {
        try {
            List<Resource> resources =
                    namespacedClient.deleteRecords(loginService.getAuthorization(), namespace, topic, dryRun);
            if (!resources.isEmpty()) {
                formatService.displayList(DELETE_RECORDS_RESPONSE, resources, TABLE, commandSpec);
            } else {
                commandSpec.commandLine().getOut().println("No record to delete.");
            }
            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, commandSpec);
            return 1;
        }
    }

    /**
     * Reset offsets for a given topic and consumer group.
     *
     * @param namespace The namespace
     * @param group The consumer group
     * @param resource The information about how to reset
     * @param dryRun Is dry run mode or not?
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int resetOffsets(
            String namespace, String group, Resource resource, boolean dryRun, CommandSpec commandSpec) {
        try {
            List<Resource> resources =
                    namespacedClient.resetOffsets(loginService.getAuthorization(), namespace, group, resource, dryRun);
            if (!resources.isEmpty()) {
                formatService.displayList(CONSUMER_GROUP_RESET_OFFSET_RESPONSE, resources, TABLE, commandSpec);
            } else {
                commandSpec.commandLine().getOut().println("No offset to reset.");
            }
            return 0;
        } catch (HttpClientResponseException e) {
            formatService.displayError(e, commandSpec);
            return 1;
        }
    }

    /**
     * Delete a consumer group.
     *
     * @param namespace The namespace
     * @param group The consumer group
     * @param dryRun Is dry run mode or not?
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int deleteGroup(String namespace, String group, boolean dryRun, CommandSpec commandSpec) {
        try {
            HttpResponse<?> response =
                    namespacedClient.deleteGroup(loginService.getAuthorization(), namespace, group, dryRun);

            // Micronaut does not throw exception on 404, so produce a 404 manually
            if (response.getStatus().equals(HttpStatus.NOT_FOUND)) {
                throw new HttpClientResponseException(response.reason(), response);
            }

            commandSpec
                    .commandLine()
                    .getOut()
                    .println(formatService.prettifyKind("ConsumerGroup") + " \"" + group + "\" deleted.");
            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, "ConsumerGroup", group, commandSpec);
            return 1;
        }
    }

    /**
     * List all API keys for a namespace.
     *
     * @param namespace The namespace
     * @param output The output format
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int listApiKeys(String namespace, Output output, CommandSpec commandSpec) {
        try {
            List<Resource> resources = namespacedClient.listApiKeys(loginService.getAuthorization(), namespace);
            if (resources != null && !resources.isEmpty()) {
                formatService.displayList(resources.getFirst().getKind(), resources, output, commandSpec);
            } else {
                commandSpec.commandLine().getOut().println("No API key to display.");
            }
            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, commandSpec);
            return 1;
        }
    }

    /**
     * Create an API key for a namespace.
     *
     * @param namespace The namespace
     * @param request The API key creation request
     * @param output The output format
     * @param dryRun Is dry run mode or not?
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int createApiKey(
            String namespace, CreateApiKeyRequest request, Output output, boolean dryRun, CommandSpec commandSpec) {
        try {
            HttpResponse<Resource> response =
                    namespacedClient.createApiKey(loginService.getAuthorization(), namespace, request, dryRun);

            // Micronaut does not throw exception on 404, so produce a 404 manually
            if (response.getStatus().equals(HttpStatus.NOT_FOUND)) {
                throw new HttpClientResponseException(response.reason(), response);
            }

            formatService.displaySingle(response.body(), output, commandSpec);
            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, commandSpec);
            return 1;
        }
    }

    /**
     * Delete the API keys of a namespace.
     *
     * @param namespace The namespace
     * @param name The API key or wildcard matching API keys
     * @param dryRun Is dry run mode or not?
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int deleteApiKeys(String namespace, String name, boolean dryRun, CommandSpec commandSpec) {
        try {
            HttpResponse<List<Resource>> response =
                    namespacedClient.deleteApiKeys(loginService.getAuthorization(), namespace, name, dryRun);

            // Micronaut does not throw exception on 404, so produce a 404 manually
            if (response.getStatus().equals(HttpStatus.NOT_FOUND)) {
                throw new HttpClientResponseException(response.reason(), response);
            }

            response.body()
                    .forEach(apiKey -> commandSpec
                            .commandLine()
                            .getOut()
                            .println(formatService.prettifyKind(apiKey.getKind()) + " \""
                                    + apiKey.getMetadata().getName() + "\" deleted."));
            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, "ApiKey", name, commandSpec);
            return 1;
        }
    }

    /**
     * List all consumer groups for a namespace.
     *
     * @param namespace The namespace
     * @param external List external consumer groups consuming topics owned by the namespace
     * @param output The output format
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int listGroups(String namespace, boolean external, Output output, CommandSpec commandSpec) {
        try {
            List<Resource> resources = external
                    ? namespacedClient.listExternalGroups(loginService.getAuthorization(), namespace)
                    : namespacedClient.listGroups(loginService.getAuthorization(), namespace);
            if (resources != null && !resources.isEmpty()) {
                formatService.displayList(resources.getFirst().getKind(), resources, output, commandSpec);
            } else {
                commandSpec.commandLine().getOut().println("No consumer group to display.");
            }
            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, commandSpec);
            return 1;
        }
    }

    /**
     * Change the state of a given connector.
     *
     * @param namespace The namespace
     * @param connector The connector name
     * @param changeConnectorState The state
     * @param commandSpec The command that triggered the action
     * @return The resource
     */
    public Optional<Resource> changeConnectorState(
            String namespace, String connector, Resource changeConnectorState, CommandSpec commandSpec) {
        try {
            HttpResponse<Resource> response = namespacedClient.changeConnectorState(
                    namespace, connector, changeConnectorState, loginService.getAuthorization());

            // Micronaut does not throw exception on 404, so produce a 404 manually
            if (response.getStatus().equals(HttpStatus.NOT_FOUND)) {
                throw new HttpClientResponseException(response.reason(), response);
            }
            return response.getBody();
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, CONNECTOR, connector, commandSpec);
            return Optional.empty();
        }
    }

    /**
     * Reset offsets for a given connector.
     *
     * @param namespace The namespace
     * @param connector The connector name
     * @param commandSpec The command that triggered the action
     * @return The resource
     */
    public Optional<Resource> resetConnectorOffsets(String namespace, String connector, CommandSpec commandSpec) {
        try {
            HttpResponse<Resource> response =
                    namespacedClient.resetConnectorOffsets(namespace, connector, loginService.getAuthorization());

            // Micronaut does not throw exception on 404, so produce a 404 manually
            if (response.getStatus().equals(HttpStatus.NOT_FOUND)) {
                throw new HttpClientResponseException(response.reason(), response);
            }

            Resource resource = response.getBody().orElse(null);
            if (resource == null) {
                return Optional.empty();
            }

            return Optional.of(resource);
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, CONNECTOR, connector, commandSpec);
            return Optional.empty();
        }
    }

    /**
     * List offsets for a given connector.
     *
     * @param namespace The namespace
     * @param connector The connector name
     * @param commandSpec The command that triggered the action
     * @return The connector offsets
     */
    public List<Resource> listConnectorOffsets(String namespace, String connector, CommandSpec commandSpec) {
        try {
            HttpResponse<List<Resource>> response =
                    namespacedClient.listConnectorOffsets(namespace, connector, loginService.getAuthorization());

            // Micronaut does not throw exception on 404, so produce a 404 manually
            if (response.getStatus().equals(HttpStatus.NOT_FOUND)) {
                throw new HttpClientResponseException(response.reason(), response);
            }

            return response.getBody().orElse(List.of());
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, CONNECTOR, connector, commandSpec);
            return List.of();
        }
    }

    /**
     * Update the config of a given subject.
     *
     * @param namespace The namespace
     * @param subject The schema subject
     * @param compatibility The compatibility to apply
     * @param alias The alias to apply
     * @param commandSpec The command that triggered the action
     * @return The resource
     */
    public Optional<Resource> updateSubjectConfig(
            String namespace,
            String subject,
            @Nullable SubjectCompatibility compatibility,
            @Nullable String alias,
            CommandSpec commandSpec) {
        try {
            Map<String, String> config = new HashMap<>();
            config.put("compatibility", compatibility != null ? compatibility.name() : null);
            config.put("alias", alias);

            HttpResponse<Resource> response =
                    namespacedClient.updateSubjectConfig(namespace, subject, config, loginService.getAuthorization());

            commandSpec
                    .commandLine()
                    .getOut()
                    .println(formatService.prettifyKind(SUBJECT_CONFIG_STATE) + " \"" + subject + "\"" + " updated.");
            return response.getBody();
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, SUBJECT, subject, commandSpec);
            return Optional.empty();
        }
    }

    /**
     * Delete the config of a given subject.
     *
     * @param namespace The namespace
     * @param subject The schema subject
     * @param commandSpec The command that triggered the action
     * @return The resource
     */
    public Optional<Resource> deleteSubjectConfig(String namespace, String subject, CommandSpec commandSpec) {
        try {
            Optional<Resource> subjectConfig = namespacedClient
                    .deleteSubjectConfig(namespace, subject, loginService.getAuthorization())
                    .getBody();

            commandSpec
                    .commandLine()
                    .getOut()
                    .println(formatService.prettifyKind(SUBJECT_CONFIG_STATE) + " \"" + subject + "\"" + " deleted.");
            return subjectConfig;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, SUBJECT, subject, commandSpec);
            return Optional.empty();
        }
    }

    /**
     * Reset user password.
     *
     * @param namespace The namespace
     * @param user The user
     * @param output The output format
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int resetPassword(String namespace, String user, Output output, CommandSpec commandSpec) {
        try {
            HttpResponse<Resource> response =
                    namespacedClient.resetPassword(namespace, user, loginService.getAuthorization());

            // Micronaut does not throw exception on 404, so produce a 404 manually
            if (response.getStatus().equals(HttpStatus.NOT_FOUND)) {
                throw new HttpClientResponseException(response.reason(), response);
            }

            formatService.displaySingle(response.body(), output, commandSpec);
            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, commandSpec);
            return 1;
        }
    }

    /**
     * List all available connect clusters for vaulting.
     *
     * @param namespace The namespace
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int listAvailableVaultsConnectClusters(String namespace, CommandSpec commandSpec) {
        try {
            List<Resource> availableConnectClusters =
                    namespacedClient.listAvailableVaultsConnectClusters(namespace, loginService.getAuthorization());
            if (!availableConnectClusters.isEmpty()) {
                formatService.displayList(CONNECT_CLUSTER, availableConnectClusters, TABLE, commandSpec);
            } else {
                commandSpec.commandLine().getOut().println("No connect cluster configured as vault.");
            }

            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, commandSpec);
            return 1;
        }
    }

    /**
     * Vault a list of passwords for a specific Kafka Connect Cluster.
     *
     * @param namespace The namespace
     * @param connectCluster The Kafka connect cluster to use for vaulting secret.
     * @param passwords The list of passwords to encrypt.
     * @param commandSpec The command that triggered the action
     * @return 0 if the command succeeded, 1 otherwise
     */
    public int vaultsOnConnectClusters(
            final String namespace,
            final String connectCluster,
            final List<String> passwords,
            CommandSpec commandSpec) {
        try {
            List<Resource> results = namespacedClient.vaultsOnConnectClusters(
                    namespace, connectCluster, passwords, loginService.getAuthorization());
            formatService.displayList(VAULT_RESPONSE, results, TABLE, commandSpec);
            return 0;
        } catch (HttpClientResponseException exception) {
            formatService.displayError(exception, commandSpec);
            return 1;
        }
    }

    /**
     * Parse resources in given directory/file.
     *
     * @param file The directory/file to parse
     * @param recursive Explore given directory recursively or not ?
     * @param commandSpec The command that triggered the action
     * @return The list of resources
     */
    public List<Resource> parseResources(Optional<File> file, boolean recursive, CommandSpec commandSpec) {
        if (file.isPresent()) {
            if (!file.get().exists()) {
                throw new ParameterException(
                        commandSpec.commandLine(),
                        "File or directory \"" + file.get().getAbsolutePath() + "\" not found.");
            }

            // List all files to process
            List<File> yamlFiles = fileService.computeYamlFileList(file.get(), recursive);
            if (yamlFiles.isEmpty()) {
                throw new ParameterException(
                        commandSpec.commandLine(),
                        "Could not find YAML or YML files in " + file.get().getName() + " directory.");
            }

            // Load each files
            return fileService.parseResourceListFromFiles(yamlFiles);
        }

        Scanner scanner = new Scanner(System.in);
        scanner.useDelimiter("\\Z");
        return fileService.parseResourceListFromString(scanner.next());
    }

    /**
     * Validate if the resources are allowed on the server for the current user. If not, throw an exception.
     *
     * @param resources The resources to validate
     * @param commandSpec The command that triggered the action
     */
    public void validateAllowedResources(List<Resource> resources, CommandSpec commandSpec) {
        List<Resource> notAllowedResourceTypes = apiResourcesService.filterNotAllowedResourceTypes(resources);
        if (!notAllowedResourceTypes.isEmpty()) {
            String kinds = notAllowedResourceTypes.stream()
                    .map(Resource::getKind)
                    .distinct()
                    .collect(Collectors.joining(", "));
            throw new ParameterException(
                    commandSpec.commandLine(), "The server does not have resource type(s) " + kinds + ".");
        }
    }

    /**
     * Prepares and sorts resources in the following order: 1. Namespace resources 2. ACLs and RoleBindings 3.
     * Connectors, ConnectClusters, KafkaStreams, and Schemas
     *
     * <p>Schemas are further ordered based on their dependencies (i.e., references), as specified by their fully
     * qualified schema names.
     *
     * @param resources The list of resources to sort
     * @param commandSpec The command that triggered the action
     * @return A sorted list of resources
     */
    public List<Resource> prepareResources(List<Resource> resources, CommandLine.Model.CommandSpec commandSpec) {
        Map<String, List<Resource>> resourcesByKind = resources.stream()
                .collect(Collectors.groupingBy(resource ->
                        List.of(NAMESPACE, ROLE_BINDING, ACL, SCHEMA).contains(resource.getKind())
                                ? resource.getKind()
                                : OTHER));

        List<Resource> sortedSchemaResources =
                prepareSchemaResources(resourcesByKind.getOrDefault(SCHEMA, List.of()), commandSpec);

        List<Resource> allResources = new ArrayList<>();
        Stream.of(
                        resourcesByKind.getOrDefault(NAMESPACE, List.of()),
                        resourcesByKind.getOrDefault(ROLE_BINDING, List.of()),
                        resourcesByKind.getOrDefault(ACL, List.of()),
                        sortedSchemaResources,
                        resourcesByKind.getOrDefault(OTHER, List.of()))
                .forEach(allResources::addAll);
        return allResources;
    }

    /**
     * Prepare and sort schema resources based on their references.
     *
     * @param resources The list of schema resources
     * @param commandSpec The command that triggered the action
     * @return A sorted list of schema resources
     */
    private List<Resource> prepareSchemaResources(List<Resource> resources, CommandSpec commandSpec) {
        Map<String, Stream<Resource>> schemasByName = new HashMap<>();
        Map<String, List<SchemaReference>> referencesByParentName = new HashMap<>();

        List<Resource> finalResources = new ArrayList<>();

        resources.forEach(resource -> {
            HashMap<String, Object> spec = new HashMap<>(resource.getSpec());
            spec.put(SCHEMA_FIELD, getSchemaContent(resource, commandSpec));
            resource.setSpec(spec);

            if (resource.getSpec().get(REFERENCES_FIELD) instanceof List<?> refs) {
                List<SchemaReference> references = new ArrayList<>();
                refs.forEach(ref -> {
                    Map<?, ?> schemaReference = (Map<?, ?>) ref;

                    if (!schemaReference.containsKey("name")) {
                        throw new ParameterException(
                                commandSpec.commandLine(), "Schema reference is missing required fields \"name\".");
                    }

                    if (!schemaReference.containsKey("subject")) {
                        throw new ParameterException(
                                commandSpec.commandLine(), "Schema reference is missing required fields \"subject\".");
                    }

                    if (!schemaReference.containsKey("version")) {
                        throw new ParameterException(
                                commandSpec.commandLine(), "Schema reference is missing required fields \"version\".");
                    }

                    references.add(new SchemaReference(
                            schemaReference.get("name").toString(),
                            schemaReference.get("subject").toString(),
                            (int) schemaReference.get("version")));
                });

                // Mock resolved references. Enough to extract schema name and sort referencesByName.
                Map<String, String> resolvedReferences = references.stream()
                        .collect(Collectors.toMap(SchemaReference::getSubject, ref -> {
                            int lastDotIndex = ref.getName().lastIndexOf(".");
                            return "{\"type\":\"record\",\"name\":\""
                                    + ref.getName().substring(lastDotIndex + 1) + "\",\"namespace\":\""
                                    + ref.getName().substring(0, lastDotIndex)
                                    + "\", \"fields\":[{\"name\":\"id\",\"type\":\"string\"}]}";
                        }));

                String name =
                        new AvroSchema(spec.get(SCHEMA_FIELD).toString(), references, resolvedReferences, null).name();

                Stream<Resource> schemasList =
                        Stream.concat(schemasByName.getOrDefault(name, Stream.of()), Stream.of(resource));
                schemasByName.put(name, schemasList);
                referencesByParentName.put(name, references);
            } else {
                finalResources.add(resource);
            }
        });

        List<Resource> sortedSchemaReference = sortSchemaReferences(referencesByParentName).stream()
                .flatMap(schemasByName::get)
                .toList();
        finalResources.addAll(sortedSchemaReference);

        return finalResources;
    }

    /**
     * Topologically sort schema references.
     *
     * @param references The schema references
     * @return A sorted list of schema names
     */
    public List<String> sortSchemaReferences(Map<String, List<SchemaReference>> references) {
        LinkedHashSet<String> sorted = new LinkedHashSet<>();
        Set<String> visiting = new HashSet<>();

        references.keySet().forEach(name -> visit(name, references, sorted, visiting));

        return new ArrayList<>(sorted);
    }

    /**
     * Visit a schema for topological sorting.
     *
     * @param name The schema name
     * @param dependencies The schema dependencies
     * @param sorted The sorted schema names
     * @param visiting The currently visiting schema names
     */
    private void visit(
            String name,
            Map<String, List<SchemaReference>> dependencies,
            LinkedHashSet<String> sorted,
            Set<String> visiting) {
        if (sorted.contains(name) || !dependencies.containsKey(name)) {
            return;
        }

        if (!visiting.add(name)) {
            throw new IllegalStateException("Cyclic dependency detected");
        }

        dependencies.getOrDefault(name, List.of()).forEach(ref -> visit(ref.getName(), dependencies, sorted, visiting));

        visiting.remove(name);
        sorted.add(name);
    }

    /**
     * Get schema content from resource spec. Either directly from "schema" field or from "schemaFile" field.
     *
     * @param resource The resource
     * @param commandSpec The command that triggered the action
     * @return The schema content
     */
    private static String getSchemaContent(Resource resource, CommandSpec commandSpec) {
        if (resource.getSpec().get(SCHEMA_FIELD) != null
                && StringUtils.isNotEmpty(resource.getSpec().get(SCHEMA_FIELD).toString())) {
            return resource.getSpec().get(SCHEMA_FIELD).toString();
        }

        try {
            return Files.readString(
                    new File(resource.getSpec().get(SCHEMA_FILE_FIELD).toString()).toPath());
        } catch (Exception _) {
            throw new ParameterException(
                    commandSpec.commandLine(),
                    "Cannot open schema file " + resource.getSpec().get(SCHEMA_FILE_FIELD)
                            + ". Schema path must be relative to the CLI.");
        }
    }
}
