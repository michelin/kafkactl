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
import static com.michelin.kafkactl.util.constant.ResourceKind.CHANGE_CONNECTOR_STATE;
import static com.michelin.kafkactl.util.constant.ResourceKind.CONNECTOR;
import static com.michelin.kafkactl.util.constant.ResourceKind.CONNECT_CLUSTER;
import static com.michelin.kafkactl.util.constant.ResourceKind.CONSUMER_GROUP_RESET_OFFSET_RESPONSE;
import static com.michelin.kafkactl.util.constant.ResourceKind.DELETE_RECORDS_RESPONSE;
import static com.michelin.kafkactl.util.constant.ResourceKind.KAFKA_USER_RESET_PASSWORD;
import static com.michelin.kafkactl.util.constant.ResourceKind.SUBJECT;
import static com.michelin.kafkactl.util.constant.ResourceKind.SUBJECT_CONFIG_STATE;
import static com.michelin.kafkactl.util.constant.ResourceKind.VAULT_RESPONSE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.michelin.kafkactl.Kafkactl;
import com.michelin.kafkactl.client.ClusterResourceClient;
import com.michelin.kafkactl.client.NamespacedResourceClient;
import com.michelin.kafkactl.model.ApiResource;
import com.michelin.kafkactl.model.Resource;
import com.michelin.kafkactl.model.SubjectCompatibility;
import com.michelin.kafkactl.model.request.CreateApiKeyRequest;
import com.michelin.kafkactl.model.request.DeleteResourceRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import picocli.CommandLine;
import picocli.CommandLine.ParameterException;

@ExtendWith(MockitoExtension.class)
class ResourceServiceTest {
    @Mock
    NamespacedResourceClient namespacedClient;

    @Mock
    ClusterResourceClient nonNamespacedClient;

    @Mock
    LoginService loginService;

    @Mock
    FormatService formatService;

    @Mock
    FileService fileService;

    @InjectMocks
    ResourceService resourceService;

    @Test
    void shouldListNamespacedApiResource() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        Resource resource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.list(any(), any(), any(), any())).thenReturn(Collections.singletonList(resource));

        int actual = resourceService.list(
                Collections.singletonList(apiResource), "namespace", "*", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService).displayList("Topic", Collections.singletonList(resource), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldListNonNamespacedApiResource() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(false)
                .synchronizable(true)
                .build();

        Resource resource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(nonNamespacedClient.list(any(), any(), any())).thenReturn(Collections.singletonList(resource));

        int actual = resourceService.list(
                Collections.singletonList(apiResource), "namespace", "*", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService).displayList("Topic", Collections.singletonList(resource), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldNotListApiResourceWhenEmptyResponse() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        when(namespacedClient.list(any(), any(), any(), any())).thenReturn(Collections.emptyList());

        int actual = resourceService.list(
                Collections.singletonList(apiResource), "namespace", "*", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);

        verify(formatService).displayNoResource(List.of(apiResource), Map.of(), "*", cmd.getCommandSpec());
        verify(formatService, never()).displayList(any(), any(), any(), any());
    }

    @Test
    void shouldNotListApiResourceWhenHttpClientResponseException() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.list(any(), any(), any(), any())).thenThrow(exception);

        int actual = resourceService.list(
                Collections.singletonList(apiResource), "namespace", "*", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldListApiResourceWhenMultipleResourceKinds() {
        ApiResource apiResourceOne = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        ApiResource apiResourceTwo = ApiResource.builder()
                .kind("Connector")
                .namespaced(true)
                .synchronizable(true)
                .path("connectors")
                .names(List.of("connects", "connect", "co"))
                .build();

        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        Resource connectorResource = Resource.builder()
                .kind("Connector")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        when(namespacedClient.list(any(), any(), any(), any()))
                .thenReturn(Collections.singletonList(topicResource))
                .thenReturn(Collections.singletonList(connectorResource));

        int actual = resourceService.list(
                List.of(apiResourceOne, apiResourceTwo), "namespace", "*", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList("Topic", Collections.singletonList(topicResource), TABLE, cmd.getCommandSpec());
        verify(formatService)
                .displayList("Connector", Collections.singletonList(connectorResource), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldListApiResourcesWhenMultipleResourceKindsAndNoResource() {
        ApiResource apiResourceOne = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        ApiResource apiResourceTwo = ApiResource.builder()
                .kind("Connector")
                .namespaced(true)
                .synchronizable(true)
                .path("connectors")
                .names(List.of("connects", "connect", "co"))
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        when(namespacedClient.list(any(), any(), any(), any()))
                .thenReturn(List.of())
                .thenReturn(List.of());

        int actual = resourceService.list(
                List.of(apiResourceOne, apiResourceTwo), "namespace", "*", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService, never()).displayList(any(), any(), any(), any());
    }

    @Test
    void shouldListMultipleApiResourcesWhenException() {
        ApiResource apiResourceOne = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        ApiResource apiResourceTwo = ApiResource.builder()
                .kind("Connector")
                .namespaced(true)
                .synchronizable(true)
                .path("connectors")
                .names(List.of("connects", "connect", "co"))
                .build();

        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.list(any(), any(), any(), any()))
                .thenReturn(Collections.singletonList(topicResource))
                .thenThrow(exception);

        int actual = resourceService.list(
                List.of(apiResourceOne, apiResourceTwo), "namespace", "*", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService)
                .displayList("Topic", Collections.singletonList(topicResource), TABLE, cmd.getCommandSpec());
        verify(formatService).displayError(exception, "Connector", "*", cmd.getCommandSpec());
    }

    @Test
    void shouldNotListApiResourceWhenNoResourceMatchesName() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        when(namespacedClient.list(any(), any(), any(), any())).thenReturn(List.of());

        int actual = resourceService.list(
                List.of(apiResource), "namespace", "*-test", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService).displayNoResource(List.of(apiResource), Map.of(), "*-test", cmd.getCommandSpec());
        verify(formatService, never()).displayList(any(), any(), any(), any());
    }

    @Test
    void shouldNotListApiResourceWhenResourceNotFound() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        when(namespacedClient.list(any(), any(), any(), any())).thenReturn(List.of());

        int actual =
                resourceService.list(List.of(apiResource), "namespace", "*", Map.of(), TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService).displayNoResource(List.of(apiResource), Map.of(), "*", cmd.getCommandSpec());
        verify(formatService, never()).displayList(any(), any(), any(), any());
    }

    @Test
    void shouldNotListApiResourceWhenNoResourceMatchesSearch() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        Map<String, String> search = Map.of("param", "value");

        when(namespacedClient.list(any(), any(), any(), any())).thenReturn(List.of());

        int actual = resourceService.list(List.of(apiResource), "namespace", "*", search, TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService).displayNoResource(List.of(apiResource), search, "*", cmd.getCommandSpec());
        verify(formatService, never()).displayList(any(), any(), any(), any());
    }

    @Test
    void shouldNotListApiResourceWhenNoSearchOption() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        when(namespacedClient.list(any(), any(), any(), any())).thenReturn(List.of());

        int actual = resourceService.list(List.of(apiResource), "namespace", "*", null, TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService, never()).displayList(any(), any(), any(), any());
    }

    @Test
    void shouldGetSingleNamespacedResourceWithTypeByExactName() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        Resource otherTopic = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("prefix_topic").build())
                .spec(Map.of())
                .build();

        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("prefix.topic").build())
                .spec(Map.of())
                .build();

        when(namespacedClient.list(any(), any(), any(), any())).thenReturn(List.of(otherTopic, topicResource));

        Resource actual = resourceService.getSingleResourceWithType(apiResource, "namespace", "prefix.topic");

        assertEquals(topicResource, actual);
        verify(namespacedClient).list(eq("namespace"), eq("topics"), eq("prefix.topic"), any());
    }

    @Test
    void shouldGetSingleNonNamespacedResourceWithType() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Namespace")
                .path("namespaces")
                .names(List.of("namespaces", "namespace", "ns"))
                .namespaced(false)
                .synchronizable(false)
                .build();

        Resource namespaceResource = Resource.builder()
                .kind("Namespace")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("myNamespace").build())
                .spec(Map.of())
                .build();

        when(nonNamespacedClient.list(any(), any(), any())).thenReturn(List.of(namespaceResource));

        Resource actual = resourceService.getSingleResourceWithType(apiResource, "namespace", "myNamespace");

        assertEquals(namespaceResource, actual);
        verify(nonNamespacedClient).list(any(), eq("namespaces"), eq(Map.of("name", "myNamespace")));
    }

    @Test
    void shouldReturnNullWhenGetSingleResourceWithTypeNotFound() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        when(namespacedClient.list(any(), any(), any(), any())).thenReturn(List.of());

        assertNull(resourceService.getSingleResourceWithType(apiResource, "namespace", "prefix.topic"));
    }

    @Test
    void shouldApplyNamespacedResourceAndHandleHttpResponseException() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.notFound());

        when(namespacedClient.apply(any(), any(), any(), any(), anyBoolean())).thenThrow(exception);

        HttpResponse<Resource> actual =
                resourceService.apply(apiResource, "namespace", topicResource, false, cmd.getCommandSpec());

        assertNull(actual);
        verify(formatService).displayError(exception, "Topic", "prefix.topic", cmd.getCommandSpec());
    }

    @Test
    void shouldApplyNamespacedResource() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());
        when(namespacedClient.apply(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(HttpResponse.ok(topicResource).header("X-Ns4kafka-Result", "created"));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        HttpResponse<Resource> actual =
                resourceService.apply(apiResource, "namespace", topicResource, false, cmd.getCommandSpec());

        assertEquals(HttpStatus.OK, actual.getStatus());
        assertEquals(topicResource, actual.body());
        assertTrue(sw.toString().contains("Topic \"prefix.topic\" created."));
    }

    @Test
    void shouldApplyNamespacedResourceNullHeaderInResponse() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());
        when(namespacedClient.apply(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(HttpResponse.ok(topicResource));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        HttpResponse<Resource> actual =
                resourceService.apply(apiResource, "namespace", topicResource, false, cmd.getCommandSpec());

        assertEquals(HttpStatus.OK, actual.getStatus());
        assertEquals(topicResource, actual.body());
        assertTrue(sw.toString().contains("Topic \"prefix.topic\"."));
    }

    @Test
    void shouldApplyNamespacedResourceWithWarningsInResponse() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        cmd.setOut(new PrintWriter(out));
        cmd.setErr(new PrintWriter(err));

        doCallRealMethod().when(formatService).prettifyKind(any());
        when(namespacedClient.apply(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(HttpResponse.ok(topicResource)
                        .header("X-Ns4kafka-Result", "created")
                        .header("X-Ns4kafka-Warnings", "first warning, second warning, third one,with a comma"));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        HttpResponse<Resource> actual =
                resourceService.apply(apiResource, "namespace", topicResource, false, cmd.getCommandSpec());

        assertEquals(HttpStatus.OK, actual.getStatus());
        assertEquals(topicResource, actual.body());
        assertTrue(out.toString().contains("Topic \"prefix.topic\" created with 3 warnings:"));
        assertTrue(out.toString().contains("- first warning"));
        assertTrue(out.toString().contains("- second warning"));
        assertTrue(out.toString().contains("- third one,with a comma"));
        assertTrue(err.toString().isBlank());
    }

    @Test
    void shouldApplyNamespacedResourceWithoutWarningOutputWhenWarningsHeaderBlank() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter err = new StringWriter();
        cmd.setErr(new PrintWriter(err));

        doCallRealMethod().when(formatService).prettifyKind(any());
        when(namespacedClient.apply(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(HttpResponse.ok(topicResource).header("X-Ns4kafka-Warnings", ""));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        HttpResponse<Resource> actual =
                resourceService.apply(apiResource, "namespace", topicResource, false, cmd.getCommandSpec());

        assertEquals(HttpStatus.OK, actual.getStatus());
        assertTrue(err.toString().isBlank());
    }

    @Test
    void shouldApplyNonNamespacedResource() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());
        when(nonNamespacedClient.apply(any(), any(), any(), anyBoolean()))
                .thenReturn(HttpResponse.ok(topicResource).header("X-Ns4kafka-Result", "created"));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(false)
                .synchronizable(true)
                .build();

        HttpResponse<Resource> actual =
                resourceService.apply(apiResource, "namespace", topicResource, false, cmd.getCommandSpec());

        assertEquals(HttpStatus.OK, actual.getStatus());
        assertEquals(topicResource, actual.body());
        assertTrue(sw.toString().contains("Topic \"prefix.topic\" created."));
    }

    @Test
    void shouldDeleteNamespacedResource() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource = Resource.builder()
                .metadata(Resource.Metadata.builder().name("name").build())
                .build();

        when(namespacedClient.delete(any()))
                .thenReturn(HttpResponse.ok(List.of(deletedResource)).header("X-Ns4kafka-Result", "created"));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "name", null, false, false, false), cmd.getCommandSpec());

        assertTrue(actual);
        assertTrue(sw.toString().contains("Topic \"name\" deleted."));
    }

    @Test
    void shouldDeleteMultipleNamespacedResources() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource1 = Resource.builder()
                .metadata(Resource.Metadata.builder().name("name1").build())
                .build();

        Resource deletedResource2 = Resource.builder()
                .metadata(Resource.Metadata.builder().name("name2").build())
                .build();

        when(namespacedClient.delete(any()))
                .thenReturn(HttpResponse.ok(List.of(deletedResource1, deletedResource2))
                        .header("X-Ns4kafka-Result", "created"));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "name*", null, false, false, false), cmd.getCommandSpec());

        assertTrue(actual);
        assertTrue(sw.toString().contains("Topic \"name1\" deleted."));
        assertTrue(sw.toString().contains("Topic \"name2\" deleted."));
    }

    @Test
    void shouldDeleteNamespacedResourceWithVersion() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource = Resource.builder()
                .metadata(Resource.Metadata.builder().name("name").build())
                .build();

        when(namespacedClient.delete(any()))
                .thenReturn(HttpResponse.ok(List.of(deletedResource)).header("X-Ns4kafka-Result", "created"));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "name", "latest", false, false, false), cmd.getCommandSpec());

        assertTrue(actual);
        assertTrue(sw.toString().contains("Topic \"name\" version latest deleted."));
    }

    @Test
    void shouldForceDeleteConnector() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource = Resource.builder()
                .metadata(Resource.Metadata.builder().name("connector").build())
                .build();

        when(namespacedClient.delete(any())).thenReturn(HttpResponse.ok(List.of(deletedResource)));

        ApiResource apiResource = ApiResource.builder()
                .kind(CONNECTOR)
                .path("connectors")
                .names(List.of("connectors", "connector", "co"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "connector", null, false, true, false), cmd.getCommandSpec());

        assertTrue(actual);
        verify(namespacedClient).delete(deleteRequest(apiResource, "connector", null, false, true, false));
    }

    @Test
    void shouldForceDeleteConnectCluster() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource = Resource.builder()
                .metadata(Resource.Metadata.builder().name("cluster").build())
                .build();

        when(namespacedClient.delete(any())).thenReturn(HttpResponse.ok(List.of(deletedResource)));

        ApiResource apiResource = ApiResource.builder()
                .kind(CONNECT_CLUSTER)
                .path("connect-clusters")
                .names(List.of("connect-clusters", "connect-cluster", "cc"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "cluster", null, false, true, false), cmd.getCommandSpec());

        assertTrue(actual);
        verify(namespacedClient).delete(deleteRequest(apiResource, "cluster", null, false, true, false));
    }

    @Test
    void shouldCascadeDeleteConnectCluster() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource = Resource.builder()
                .metadata(Resource.Metadata.builder().name("cluster").build())
                .build();

        when(namespacedClient.delete(any())).thenReturn(HttpResponse.ok(List.of(deletedResource)));

        ApiResource apiResource = ApiResource.builder()
                .kind(CONNECT_CLUSTER)
                .path("connect-clusters")
                .names(List.of("connect-clusters", "connect-cluster", "cc"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "cluster", null, false, false, true), cmd.getCommandSpec());

        assertTrue(actual);
        verify(namespacedClient).delete(deleteRequest(apiResource, "cluster", null, false, false, true));
    }

    @Test
    void shouldForceCascadeDeleteConnectCluster() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource = Resource.builder()
                .metadata(Resource.Metadata.builder().name("cluster").build())
                .build();

        when(namespacedClient.delete(any())).thenReturn(HttpResponse.ok(List.of(deletedResource)));

        ApiResource apiResource = ApiResource.builder()
                .kind(CONNECT_CLUSTER)
                .path("connect-clusters")
                .names(List.of("connect-clusters", "connect-cluster", "cc"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "cluster", null, false, true, true), cmd.getCommandSpec());

        assertTrue(actual);
        verify(namespacedClient).delete(deleteRequest(apiResource, "cluster", null, false, true, true));
    }

    @Test
    void shouldPassForceCascadeForUnsupportedResource() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource = Resource.builder()
                .metadata(Resource.Metadata.builder().name("topic").build())
                .build();

        when(namespacedClient.delete(any())).thenReturn(HttpResponse.ok(List.of(deletedResource)));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "topic", null, false, true, true), cmd.getCommandSpec());

        assertTrue(actual);
        verify(namespacedClient).delete(deleteRequest(apiResource, "topic", null, false, true, true));
    }

    @Test
    void shouldDeleteNonNamespacedResource() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource = Resource.builder()
                .metadata(Resource.Metadata.builder().name("name").build())
                .build();

        when(nonNamespacedClient.delete(any(), any(), any(), anyBoolean()))
                .thenReturn(HttpResponse.ok(List.of(deletedResource)).header("X-Ns4kafka-Result", "created"));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(false)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "name", null, false, false, false), cmd.getCommandSpec());

        assertTrue(actual);
        assertTrue(sw.toString().contains("Topic \"name\" deleted."));
    }

    @Test
    void shouldDeleteMultipleNonNamespacedResources() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());

        Resource deletedResource1 = Resource.builder()
                .metadata(Resource.Metadata.builder().name("name1").build())
                .build();

        Resource deletedResource2 = Resource.builder()
                .metadata(Resource.Metadata.builder().name("name2").build())
                .build();

        when(nonNamespacedClient.delete(any(), any(), any(), anyBoolean()))
                .thenReturn(HttpResponse.ok(List.of(deletedResource1, deletedResource2))
                        .header("X-Ns4kafka-Result", "created"));

        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(false)
                .synchronizable(true)
                .build();

        boolean actual = resourceService.delete(
                apiResource, deleteRequest(apiResource, "name*", null, false, false, false), cmd.getCommandSpec());

        assertTrue(actual);
        assertTrue(sw.toString().contains("Topic \"name1\" deleted."));
        assertTrue(sw.toString().contains("Topic \"name2\" deleted."));
    }

    @Test
    void shouldDeleteNamespacedResourceAndHandleHttpResponseException() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.delete(any())).thenThrow(exception);

        boolean actual = resourceService.delete(
                apiResource,
                deleteRequest(apiResource, "prefix.topic", null, false, false, false),
                cmd.getCommandSpec());

        assertFalse(actual);
        verify(formatService).displayError(exception, "Topic", "prefix.topic", cmd.getCommandSpec());
    }

    @Test
    void shouldNotDeleteWhenNamespacedResourceNotFound() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.delete(any())).thenReturn(HttpResponse.notFound());

        boolean actual = resourceService.delete(
                apiResource,
                deleteRequest(apiResource, "prefix.topic", null, false, false, false),
                cmd.getCommandSpec());

        assertFalse(actual);
        verify(formatService)
                .displayError(
                        argThat(exception -> exception.getStatus().equals(HttpStatus.NOT_FOUND)
                                && exception.getMessage().equals("Not Found")),
                        eq("Topic"),
                        eq("prefix.topic"),
                        eq(cmd.getCommandSpec()));
    }

    @Test
    void shouldNotDeleteWhenNonNamespacedResourceNotFound() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(false)
                .synchronizable(true)
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(nonNamespacedClient.delete(any(), any(), any(), anyBoolean())).thenReturn(HttpResponse.notFound());

        boolean actual = resourceService.delete(
                apiResource,
                deleteRequest(apiResource, "prefix.topic", null, false, false, false),
                cmd.getCommandSpec());

        assertFalse(actual);
        verify(formatService)
                .displayError(
                        argThat(exception -> exception.getStatus().equals(HttpStatus.NOT_FOUND)
                                && exception.getMessage().equals("Not Found")),
                        eq("Topic"),
                        eq("prefix.topic"),
                        eq(cmd.getCommandSpec()));
    }

    private static DeleteResourceRequest deleteRequest(
            ApiResource apiResource, String name, String version, boolean dryRun, boolean force, boolean cascade) {
        return new DeleteResourceRequest(
                "namespace", apiResource.getPath(), null, name, version, dryRun, force, cascade);
    }

    @Test
    void shouldImportAllResources() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.importResources(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(Collections.singletonList(topicResource));

        int actual = resourceService.importAll(
                Collections.singletonList(apiResource), "namespace", "*", false, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList("Topic", Collections.singletonList(topicResource), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldImportNoResource() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        when(namespacedClient.importResources(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(Collections.emptyList());

        int actual = resourceService.importAll(
                Collections.singletonList(apiResource), "namespace", "*", false, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("No topic to import."));
    }

    @Test
    void shouldNotImportAllResources() {
        ApiResource apiResource = ApiResource.builder()
                .kind("Topic")
                .path("topics")
                .names(List.of("topics", "topic", "to"))
                .namespaced(true)
                .synchronizable(true)
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.importResources(any(), any(), any(), any(), anyBoolean()))
                .thenThrow(exception);

        int actual = resourceService.importAll(
                Collections.singletonList(apiResource), "namespace", "*", false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldDeleteRecordsSuccess() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.deleteRecords(any(), any(), any(), anyBoolean()))
                .thenReturn(Collections.singletonList(topicResource));

        int actual = resourceService.deleteRecords("namespace", "topic", false, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList(
                        DELETE_RECORDS_RESPONSE, Collections.singletonList(topicResource), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldDeleteRecordsEmpty() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        when(namespacedClient.deleteRecords(any(), any(), any(), anyBoolean())).thenReturn(Collections.emptyList());

        int actual = resourceService.deleteRecords("namespace", "topic", false, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("No record to delete."));
    }

    @Test
    void shouldDeleteRecordsFail() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.deleteRecords(any(), any(), any(), anyBoolean())).thenThrow(exception);

        int actual = resourceService.deleteRecords("namespace", "topic", false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldResetOffsetsSuccess() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.resetOffsets(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(Collections.singletonList(topicResource));

        int actual = resourceService.resetOffsets("namespace", "topic", topicResource, false, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList(
                        CONSUMER_GROUP_RESET_OFFSET_RESPONSE,
                        Collections.singletonList(topicResource),
                        TABLE,
                        cmd.getCommandSpec());
    }

    @Test
    void shouldResetOffsetsEmpty() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        when(namespacedClient.resetOffsets(any(), any(), any(), any(), anyBoolean()))
                .thenReturn(Collections.emptyList());

        int actual = resourceService.resetOffsets("namespace", "topic", topicResource, false, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("No offset to reset."));
    }

    @Test
    void shouldResetOffsetsFail() {
        Resource topicResource = Resource.builder()
                .kind("Topic")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("prefix.topic")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.resetOffsets(any(), any(), any(), any(), anyBoolean()))
                .thenThrow(exception);

        int actual = resourceService.resetOffsets("namespace", "topic", topicResource, false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldDeleteGroupSuccess() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        doCallRealMethod().when(formatService).prettifyKind(any());
        when(namespacedClient.deleteGroup(any(), any(), any(), anyBoolean())).thenReturn(HttpResponse.noContent());

        int actual = resourceService.deleteGroup("namespace", "group", false, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("Consumer group \"group\" deleted."));
    }

    @Test
    void shouldDeleteGroupNotFound() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.deleteGroup(any(), any(), any(), anyBoolean())).thenReturn(HttpResponse.notFound());

        int actual = resourceService.deleteGroup("namespace", "group", false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService)
                .displayError(
                        any(HttpClientResponseException.class),
                        eq("ConsumerGroup"),
                        eq("group"),
                        eq(cmd.getCommandSpec()));
    }

    @Test
    void shouldDeleteGroupFail() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());

        when(namespacedClient.deleteGroup(any(), any(), any(), anyBoolean())).thenThrow(exception);

        int actual = resourceService.deleteGroup("namespace", "group", false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, "ConsumerGroup", "group", cmd.getCommandSpec());
    }

    @Test
    void shouldListApiKeysSuccess() {
        Resource apiKeyResource = Resource.builder()
                .kind("ApiKey")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("ABC123")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.listApiKeys(any(), any())).thenReturn(Collections.singletonList(apiKeyResource));

        int actual = resourceService.listApiKeys("namespace", TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList("ApiKey", Collections.singletonList(apiKeyResource), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldListApiKeysWhenEmpty() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        when(namespacedClient.listApiKeys(any(), any())).thenReturn(Collections.emptyList());

        int actual = resourceService.listApiKeys("namespace", TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("No API key to display."));
    }

    @Test
    void shouldListApiKeysFail() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());

        when(namespacedClient.listApiKeys(any(), any())).thenThrow(exception);

        int actual = resourceService.listApiKeys("namespace", TABLE, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldCreateApiKey() {
        Resource apiKeyResource = Resource.builder()
                .kind("ApiKey")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("ABC123").build())
                .spec(Map.of("secret", "secret"))
                .build();
        CreateApiKeyRequest request = new CreateApiKeyRequest("name", null, null, "KafkaCluster");

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(loginService.getAuthorization()).thenReturn("token");
        when(namespacedClient.createApiKey("token", "namespace", request, true))
                .thenReturn(HttpResponse.ok(apiKeyResource));

        int actual = resourceService.createApiKey("namespace", request, TABLE, true, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService).displaySingle(apiKeyResource, TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldCreateApiKeyNotFound() {
        CreateApiKeyRequest request = new CreateApiKeyRequest("name", null, null, "KafkaCluster");

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.createApiKey(any(), any(), any(), anyBoolean())).thenReturn(HttpResponse.notFound());

        int actual = resourceService.createApiKey("namespace", request, TABLE, false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService)
                .displayError(
                        argThat(exception -> exception.getStatus().equals(HttpStatus.NOT_FOUND)),
                        eq(cmd.getCommandSpec()));
    }

    @Test
    void shouldCreateApiKeyFail() {
        CreateApiKeyRequest request = new CreateApiKeyRequest("name", null, null, "KafkaCluster");
        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.createApiKey(any(), any(), any(), anyBoolean())).thenThrow(exception);

        int actual = resourceService.createApiKey("namespace", request, TABLE, false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldDeleteApiKeys() {
        Resource firstApiKey = Resource.builder()
                .kind("ApiKey")
                .metadata(Resource.Metadata.builder().name("ABC123").build())
                .build();
        Resource secondApiKey = Resource.builder()
                .kind("ApiKey")
                .metadata(Resource.Metadata.builder().name("ABC456").build())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        when(loginService.getAuthorization()).thenReturn("token");
        when(namespacedClient.deleteApiKeys("token", "namespace", "ABC*", true))
                .thenReturn(HttpResponse.ok(List.of(firstApiKey, secondApiKey)));
        when(formatService.prettifyKind("ApiKey")).thenReturn("Api key");

        int actual = resourceService.deleteApiKeys("namespace", "ABC*", true, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("Api key \"ABC123\" deleted."));
        assertTrue(sw.toString().contains("Api key \"ABC456\" deleted."));
    }

    @Test
    void shouldDeleteApiKeysNotFound() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.deleteApiKeys(any(), any(), any(), anyBoolean())).thenReturn(HttpResponse.notFound());

        int actual = resourceService.deleteApiKeys("namespace", "ABC123", false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService)
                .displayError(
                        argThat(exception -> exception.getStatus().equals(HttpStatus.NOT_FOUND)),
                        eq("ApiKey"),
                        eq("ABC123"),
                        eq(cmd.getCommandSpec()));
    }

    @Test
    void shouldDeleteApiKeysFail() {
        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.deleteApiKeys(any(), any(), any(), anyBoolean())).thenThrow(exception);

        int actual = resourceService.deleteApiKeys("namespace", "ABC123", false, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, "ApiKey", "ABC123", cmd.getCommandSpec());
    }

    @Test
    void shouldListGroupsSuccess() {
        Resource groupResource = Resource.builder()
                .kind("ConsumerGroup")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("group")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.listGroups(any(), any())).thenReturn(Collections.singletonList(groupResource));

        int actual = resourceService.listGroups("namespace", false, TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList("ConsumerGroup", Collections.singletonList(groupResource), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldListExternalGroupsSuccess() {
        Resource groupResource = Resource.builder()
                .kind("ConsumerGroup")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder()
                        .name("group")
                        .creationTimestamp(Date.from(Instant.parse("2000-01-01T01:00:00.00Z")))
                        .build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.listExternalGroups(any(), any())).thenReturn(Collections.singletonList(groupResource));

        int actual = resourceService.listGroups("namespace", true, TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList("ConsumerGroup", Collections.singletonList(groupResource), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldListGroupsWhenEmpty() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        when(namespacedClient.listGroups(any(), any())).thenReturn(Collections.emptyList());

        int actual = resourceService.listGroups("namespace", false, TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("No consumer group to display."));
    }

    @Test
    void shouldListExternalGroupsWhenEmpty() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        when(namespacedClient.listExternalGroups(any(), any())).thenReturn(Collections.emptyList());

        int actual = resourceService.listGroups("namespace", true, TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("No consumer group to display."));
    }

    @Test
    void shouldListExternalGroupsWhenNull() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        when(namespacedClient.listExternalGroups(any(), any())).thenReturn(null);

        int actual = resourceService.listGroups("namespace", true, TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("No consumer group to display."));
    }

    @Test
    void shouldListGroupsFail() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());

        when(namespacedClient.listGroups(any(), any())).thenThrow(exception);

        int actual = resourceService.listGroups("namespace", false, TABLE, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldListExternalGroupsFail() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());

        when(namespacedClient.listExternalGroups(any(), any())).thenThrow(exception);

        int actual = resourceService.listGroups("namespace", true, TABLE, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldChangeConnectorState() {
        Resource changeConnectorStateResource = Resource.builder()
                .kind(CHANGE_CONNECTOR_STATE)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("connector").build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.changeConnectorState(any(), any(), any(), any()))
                .thenReturn(HttpResponse.ok(changeConnectorStateResource));

        Optional<Resource> actual = resourceService.changeConnectorState(
                "namespace", "connector", changeConnectorStateResource, cmd.getCommandSpec());

        assertTrue(actual.isPresent());
        assertEquals(changeConnectorStateResource, actual.get());
    }

    @Test
    void shouldChangeConnectorStateNotFound() {
        Resource changeConnectorStateResource = Resource.builder()
                .kind(CHANGE_CONNECTOR_STATE)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("connector").build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.changeConnectorState(any(), any(), any(), any()))
                .thenReturn(HttpResponse.notFound(changeConnectorStateResource));

        Optional<Resource> actual = resourceService.changeConnectorState(
                "namespace", "connector", changeConnectorStateResource, cmd.getCommandSpec());

        assertTrue(actual.isEmpty());
        verify(formatService)
                .displayError(
                        argThat(exception -> exception.getStatus().equals(HttpStatus.NOT_FOUND)
                                && exception.getMessage().equals("Not Found")),
                        eq(CONNECTOR),
                        eq("connector"),
                        eq(cmd.getCommandSpec()));
    }

    @Test
    void shouldChangeConnectorStateFail() {
        Resource changeConnectorStateResource = Resource.builder()
                .kind(CHANGE_CONNECTOR_STATE)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("connector").build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.changeConnectorState(any(), any(), any(), any())).thenThrow(exception);

        Optional<Resource> actual = resourceService.changeConnectorState(
                "namespace", "connector", changeConnectorStateResource, cmd.getCommandSpec());

        assertTrue(actual.isEmpty());
        verify(formatService).displayError(exception, CONNECTOR, "connector", cmd.getCommandSpec());
    }

    @Test
    void shouldResetConnectorOffsets() {
        Resource resetOffsetsResource = Resource.builder()
                .kind("ConnectorResetOffsetsResponse")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("connector").build())
                .status(Map.of("code", "Offsets for connector connector reset successfully"))
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.resetConnectorOffsets(any(), any(), any()))
                .thenReturn(HttpResponse.ok(resetOffsetsResource));

        Optional<Resource> actual =
                resourceService.resetConnectorOffsets("namespace", "connector", cmd.getCommandSpec());

        assertTrue(actual.isPresent());
        assertEquals(resetOffsetsResource, actual.get());
    }

    @Test
    void shouldResetConnectorOffsetsNotFound() {
        Resource resetOffsetsResource = Resource.builder()
                .kind("ConnectorResetOffsetsResponse")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("connector").build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.resetConnectorOffsets(any(), any(), any()))
                .thenReturn(HttpResponse.notFound(resetOffsetsResource));

        Optional<Resource> actual =
                resourceService.resetConnectorOffsets("namespace", "connector", cmd.getCommandSpec());

        assertTrue(actual.isEmpty());
        verify(formatService)
                .displayError(
                        argThat(exception -> exception.getStatus().equals(HttpStatus.NOT_FOUND)
                                && exception.getMessage().equals("Not Found")),
                        eq(CONNECTOR),
                        eq("connector"),
                        eq(cmd.getCommandSpec()));
    }

    @Test
    void shouldResetConnectorOffsetsFail() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.resetConnectorOffsets(any(), any(), any())).thenThrow(exception);

        Optional<Resource> actual =
                resourceService.resetConnectorOffsets("namespace", "connector", cmd.getCommandSpec());

        assertTrue(actual.isEmpty());
        verify(formatService).displayError(exception, CONNECTOR, "connector", cmd.getCommandSpec());
    }

    @Test
    void shouldListConnectorOffsets() {
        Resource connectorOffset = Resource.builder()
                .kind("ConnectorOffsetResponse")
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("connector").build())
                .spec(Map.of("topic", "topic", "partition", 0, "offset", 42L))
                .build();
        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.listConnectorOffsets(any(), any(), any()))
                .thenReturn(HttpResponse.ok(List.of(connectorOffset)));

        List<Resource> actual = resourceService.listConnectorOffsets("namespace", "connector", cmd.getCommandSpec());

        assertEquals(List.of(connectorOffset), actual);
    }

    @Test
    void shouldNotListConnectorOffsetsNotFound() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.listConnectorOffsets(any(), any(), any()))
                .thenReturn(HttpResponse.notFound(List.<Resource>of()));

        List<Resource> actual = resourceService.listConnectorOffsets("namespace", "connector", cmd.getCommandSpec());

        assertTrue(actual.isEmpty());
        verify(formatService)
                .displayError(
                        argThat(exception -> exception.getStatus().equals(HttpStatus.NOT_FOUND)
                                && exception.getMessage().equals("Not Found")),
                        eq(CONNECTOR),
                        eq("connector"),
                        eq(cmd.getCommandSpec()));
    }

    @Test
    void shouldNotListConnectorOffsets() {
        CommandLine cmd = new CommandLine(new Kafkactl());
        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.listConnectorOffsets(any(), any(), any())).thenThrow(exception);

        List<Resource> actual = resourceService.listConnectorOffsets("namespace", "connector", cmd.getCommandSpec());

        assertTrue(actual.isEmpty());
        verify(formatService).displayError(exception, CONNECTOR, "connector", cmd.getCommandSpec());
    }

    @Test
    void shouldUpdateSubjectConfig() {
        Resource updateSubjectConfigResource = Resource.builder()
                .kind(SUBJECT_CONFIG_STATE)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("subject").build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.updateSubjectConfig(any(), any(), any(), any()))
                .thenReturn(HttpResponse.ok(updateSubjectConfigResource));

        Optional<Resource> actual = resourceService.updateSubjectConfig(
                "namespace", "subject", SubjectCompatibility.FORWARD_TRANSITIVE, null, cmd.getCommandSpec());

        assertTrue(actual.isPresent());
        assertEquals(updateSubjectConfigResource, actual.get());

        verify(namespacedClient)
                .updateSubjectConfig(
                        eq("namespace"),
                        eq("subject"),
                        argThat(config -> "FORWARD_TRANSITIVE".equals(config.get("compatibility"))),
                        any());
    }

    @Test
    void shouldNotUpdateSubjectConfig() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.updateSubjectConfig(any(), any(), any(), any())).thenThrow(exception);

        Optional<Resource> actual = resourceService.updateSubjectConfig(
                "namespace", "subject", SubjectCompatibility.FORWARD_TRANSITIVE, null, cmd.getCommandSpec());

        assertTrue(actual.isEmpty());
        verify(formatService).displayError(exception, SUBJECT, "subject", cmd.getCommandSpec());
    }

    @Test
    void shouldDeleteSubjectConfig() {
        Resource deleteSubjectConfigResource = Resource.builder()
                .kind(SUBJECT_CONFIG_STATE)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("subject").build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.deleteSubjectConfig(any(), any(), any()))
                .thenReturn(HttpResponse.ok(deleteSubjectConfigResource));

        Optional<Resource> actual = resourceService.deleteSubjectConfig("namespace", "subject", cmd.getCommandSpec());

        assertTrue(actual.isPresent());
        assertEquals(deleteSubjectConfigResource, actual.get());
    }

    @Test
    void shouldNotDeleteSubjectConfig() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.deleteSubjectConfig(any(), any(), any())).thenThrow(exception);

        Optional<Resource> actual = resourceService.deleteSubjectConfig("namespace", "subject", cmd.getCommandSpec());

        assertTrue(actual.isEmpty());
        verify(formatService).displayError(exception, SUBJECT, "subject", cmd.getCommandSpec());
    }

    @Test
    void shouldResetPassword() {
        Resource changeSchemaCompatResource = Resource.builder()
                .kind(KAFKA_USER_RESET_PASSWORD)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("user").build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.resetPassword(any(), any(), any()))
                .thenReturn(HttpResponse.ok(changeSchemaCompatResource));

        int actual = resourceService.resetPassword("namespace", "username", TABLE, cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService).displaySingle(changeSchemaCompatResource, TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldResetPasswordNotFound() {
        Resource changeConnectorStateResource = Resource.builder()
                .kind(KAFKA_USER_RESET_PASSWORD)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("prefix.topic").build())
                .spec(Map.of())
                .build();

        CommandLine cmd = new CommandLine(new Kafkactl());

        when(namespacedClient.resetPassword(any(), any(), any()))
                .thenReturn(HttpResponse.notFound(changeConnectorStateResource));

        int actual = resourceService.resetPassword("namespace", "username", TABLE, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService)
                .displayError(
                        argThat(exception -> exception.getStatus().equals(HttpStatus.NOT_FOUND)
                                && exception.getMessage().equals("Not Found")),
                        eq(cmd.getCommandSpec()));
    }

    @Test
    void shouldResetPasswordFail() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.resetPassword(any(), any(), any())).thenThrow(exception);

        int actual = resourceService.resetPassword("namespace", "username", TABLE, cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldListAvailableVaultsConnectClusters() {
        Resource availableVaults = Resource.builder()
                .kind(CONNECT_CLUSTER)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("connectCluster").build())
                .spec(Map.of())
                .build();

        when(namespacedClient.listAvailableVaultsConnectClusters(any(), any()))
                .thenReturn(Collections.singletonList(availableVaults));

        CommandLine cmd = new CommandLine(new Kafkactl());

        int actual = resourceService.listAvailableVaultsConnectClusters("namespace", cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList(CONNECT_CLUSTER, Collections.singletonList(availableVaults), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldListAvailableVaultsConnectClustersWhenEmpty() {
        when(namespacedClient.listAvailableVaultsConnectClusters(any(), any())).thenReturn(Collections.emptyList());

        CommandLine cmd = new CommandLine(new Kafkactl());
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        int actual = resourceService.listAvailableVaultsConnectClusters("namespace", cmd.getCommandSpec());

        assertEquals(0, actual);
        assertTrue(sw.toString().contains("No connect cluster configured as vault."));
    }

    @Test
    void shouldListAvailableVaultsConnectClustersAndThrowException() {
        HttpClientResponseException exception = new HttpClientResponseException("error", HttpResponse.serverError());
        when(namespacedClient.listAvailableVaultsConnectClusters(any(), any())).thenThrow(exception);

        CommandLine cmd = new CommandLine(new Kafkactl());

        int actual = resourceService.listAvailableVaultsConnectClusters("namespace", cmd.getCommandSpec());

        assertEquals(1, actual);
        verify(formatService).displayError(exception, cmd.getCommandSpec());
    }

    @Test
    void shouldVaultsOnConnectClusters() {
        Resource availableVaults = Resource.builder()
                .kind(CONNECT_CLUSTER)
                .apiVersion("v1")
                .metadata(Resource.Metadata.builder().name("connectCluster").build())
                .spec(Map.of())
                .build();

        when(namespacedClient.vaultsOnConnectClusters(any(), any(), any(), any()))
                .thenReturn(Collections.singletonList(availableVaults));

        CommandLine cmd = new CommandLine(new Kafkactl());

        int actual = resourceService.vaultsOnConnectClusters(
                "namespace", "connectCluster", Collections.singletonList("passwd"), cmd.getCommandSpec());

        assertEquals(0, actual);
        verify(formatService)
                .displayList(VAULT_RESPONSE, Collections.singletonList(availableVaults), TABLE, cmd.getCommandSpec());
    }

    @Test
    void shouldParse() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        doCallRealMethod().when(fileService).computeYamlFileList(any(), anyBoolean());
        doCallRealMethod().when(fileService).parseResourceListFromFiles(any());

        List<Resource> actual = resourceService.parseResources(
                Optional.of(new File("src/test/resources/topics/topic.yml")), false, cmd.getCommandSpec());

        assertEquals(1, actual.size());
        assertEquals("Topic", actual.getFirst().getKind());
        assertEquals("myPrefix.topic", actual.getFirst().getMetadata().getName());
        assertEquals(3, actual.getFirst().getSpec().get("replicationFactor"));
        assertEquals(3, actual.getFirst().getSpec().get("partitions"));
    }

    @Test
    void shouldNotParseWhenFileDoesNotExist() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        Optional<File> file = Optional.of(new File("src/test/resources/topics/unknown.yml"));
        CommandLine.Model.CommandSpec spec = cmd.getCommandSpec();

        assertThrows(ParameterException.class, () -> resourceService.parseResources(file, false, spec));
    }

    @Test
    void shouldNotParseWhenNoYamlFilesInDirectory() {
        CommandLine cmd = new CommandLine(new Kafkactl());

        when(fileService.computeYamlFileList(any(), anyBoolean())).thenReturn(Collections.emptyList());

        Optional<File> file = Optional.of(new File("src/test/resources/topics/topic.yml"));
        CommandLine.Model.CommandSpec spec = cmd.getCommandSpec();
        ParameterException actual =
                assertThrows(ParameterException.class, () -> resourceService.parseResources(file, false, spec));

        assertEquals("Could not find YAML or YML files in topic.yml directory.", actual.getMessage());
    }
}
