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
package com.michelin.kafkactl.client;

import com.michelin.kafkactl.model.Resource;
import com.michelin.kafkactl.model.request.CreateApiKeyRequest;
import com.michelin.kafkactl.model.request.DeleteResourceRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Delete;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.QueryValue;
import io.micronaut.http.annotation.RequestBean;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.ReadTimeoutException;
import io.micronaut.retry.annotation.Retryable;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Namespaced resource client. */
@Client("${kafkactl.api}/api/namespaces/")
public interface NamespacedResourceClient {
    /**
     * Delete a given resource.
     *
     * @param request The delete resource request
     * @return The delete response
     */
    @Delete("{namespace}/{kind}{?name,version,dryrun,force,cascade}")
    @Retryable(
            delay = "${kafkactl.retry.delay}",
            attempts = "${kafkactl.retry.attempt}",
            multiplier = "${kafkactl.retry.multiplier}",
            includes = ReadTimeoutException.class)
    HttpResponse<List<Resource>> delete(@RequestBean DeleteResourceRequest request);

    /**
     * Apply a given resource.
     *
     * @param namespace The namespace
     * @param kind The kind of resource
     * @param token The auth token
     * @param resource The resource to apply
     * @param dryrun Is dry-run mode or not?
     * @return The resource
     */
    @Post("{namespace}/{kind}{?dryrun}")
    @Retryable(
            delay = "${kafkactl.retry.delay}",
            attempts = "${kafkactl.retry.attempt}",
            multiplier = "${kafkactl.retry.multiplier}",
            includes = ReadTimeoutException.class)
    HttpResponse<Resource> apply(
            String namespace,
            String kind,
            @Header("Authorization") String token,
            @Body Resource resource,
            @QueryValue boolean dryrun);

    /**
     * List all resources.
     *
     * @param namespace The namespace
     * @param kind The kind of resource
     * @param name The name of the resource
     * @param token The auth token
     * @return The list of resources
     */
    @Get("{namespace}/{kind}{?name}")
    List<Resource> list(
            String namespace, String kind, @Nullable @QueryValue String name, @Header("Authorization") String token);

    /**
     * Imports the unsynchronized given type of resource.
     *
     * @param namespace The namespace
     * @param kind The kind of resource
     * @param token The auth token
     * @param dryrun Is dry-run mode or not?
     * @return The list of imported resources
     */
    @Post("{namespace}/{kind}/_/import{?name,dryrun}")
    List<Resource> importResources(
            String namespace,
            String kind,
            @Header("Authorization") String token,
            @QueryValue String name,
            @QueryValue boolean dryrun);

    /**
     * Delete records for a given topic.
     *
     * @param token The authentication token
     * @param namespace The namespace
     * @param topic The topic to delete records
     * @param dryrun Is dry run mode or not?
     * @return The deleted records response
     */
    @Post("{namespace}/topics/{topic}/delete-records{?dryrun}")
    List<Resource> deleteRecords(
            @Header("Authorization") String token, String namespace, String topic, @QueryValue boolean dryrun);

    /**
     * Reset offsets for a given topic and consumer group.
     *
     * @param token The authentication token
     * @param namespace The namespace
     * @param consumerGroupName The consumer group
     * @param json The information about how to reset
     * @param dryrun Is dry run mode or not?
     * @return The reset offsets response
     */
    @Post("{namespace}/consumer-groups/{consumerGroupName}/reset{?dryrun}")
    List<Resource> resetOffsets(
            @Header("Authorization") String token,
            String namespace,
            String consumerGroupName,
            @Body Resource json,
            @QueryValue boolean dryrun);

    /**
     * Delete a consumer group.
     *
     * @param token The authentication token
     * @param namespace The namespace
     * @param consumerGroupName The consumer group
     * @param dryrun Is dry run mode or not?
     * @return The delete response
     */
    @Delete("{namespace}/consumer-groups/{consumerGroupName}{?dryrun}")
    HttpResponse<Void> deleteGroup(
            @Header("Authorization") String token,
            String namespace,
            String consumerGroupName,
            @QueryValue boolean dryrun);

    /**
     * List all API keys for a namespace.
     *
     * @param token The authentication token
     * @param namespace The namespace
     * @return The list of API keys
     */
    @Get("{namespace}/api-keys")
    List<Resource> listApiKeys(@Header("Authorization") String token, String namespace);

    /**
     * Create an API key for a namespace.
     *
     * @param token The authentication token
     * @param namespace The namespace
     * @param request The API key creation request
     * @param dryrun Is dry run mode or not?
     * @return The created API key
     */
    @Post("{namespace}/api-keys{?dryrun}")
    HttpResponse<Resource> createApiKey(
            @Header("Authorization") String token,
            String namespace,
            @Body CreateApiKeyRequest request,
            @QueryValue boolean dryrun);

    /**
     * Delete the API keys of a namespace.
     *
     * @param token The authentication token
     * @param namespace The namespace
     * @param name The API key or wildcard matching API keys
     * @param dryrun Is dry run mode or not?
     * @return The deleted API keys
     */
    @Delete("{namespace}/api-keys{?name,dryrun}")
    HttpResponse<List<Resource>> deleteApiKeys(
            @Header("Authorization") String token,
            String namespace,
            @QueryValue String name,
            @QueryValue boolean dryrun);

    /**
     * List all consumer groups for a namespace.
     *
     * @param token The authentication token
     * @param namespace The namespace
     * @return The list of consumer groups
     */
    @Get("{namespace}/consumer-groups")
    List<Resource> listGroups(@Header("Authorization") String token, String namespace);

    /**
     * List all external consumer groups consuming topics owned by a namespace.
     *
     * @param token The authentication token
     * @param namespace The namespace
     * @return The list of external consumer groups
     */
    @Get("{namespace}/consumer-groups/_/external")
    List<Resource> listExternalGroups(@Header("Authorization") String token, String namespace);

    /**
     * Change the state of a given connector.
     *
     * @param namespace The namespace
     * @param connector The connector to change
     * @param changeConnectorState The state
     * @param token The auth token
     * @return The change state response
     */
    @Post("{namespace}/connectors/{connector}/change-state")
    HttpResponse<Resource> changeConnectorState(
            String namespace,
            String connector,
            @Body Resource changeConnectorState,
            @Header("Authorization") String token);

    /**
     * Change the subject config.
     *
     * @param namespace The namespace
     * @param subject The subject
     * @param config The config to apply
     * @param token The auth token
     * @return The change compatibility response
     */
    @Post("{namespace}/schemas/{subject}/config")
    HttpResponse<Resource> updateSubjectConfig(
            String namespace, String subject, @Body Map<String, String> config, @Header("Authorization") String token);

    /**
     * Delete the subject config.
     *
     * @param namespace The namespace
     * @param subject The subject
     * @param token The auth token
     * @return The change compatibility response
     */
    @Delete("{namespace}/schemas/{subject}/config")
    HttpResponse<Resource> deleteSubjectConfig(String namespace, String subject, @Header("Authorization") String token);

    /**
     * Reset password of a given user.
     *
     * @param namespace The namespace
     * @param user The user
     * @param token The auth token
     * @return The reset password response
     */
    @Post("{namespace}/users/{user}/reset-password")
    HttpResponse<Resource> resetPassword(String namespace, String user, @Header("Authorization") String token);

    /**
     * Reset offsets for a given connector.
     *
     * @param namespace The namespace
     * @param connector The connector to reset offsets for
     * @param token The auth token
     * @return The reset offsets response
     */
    @Delete("{namespace}/connectors/{connector}/offsets")
    @Retryable(
            delay = "${kafkactl.retry.delay}",
            attempts = "${kafkactl.retry.attempt}",
            multiplier = "${kafkactl.retry.multiplier}",
            includes = ReadTimeoutException.class)
    HttpResponse<Resource> resetConnectorOffsets(
            String namespace, String connector, @Header("Authorization") String token);

    /**
     * List offsets for a given connector.
     *
     * @param namespace The namespace
     * @param connector The connector to list offsets for
     * @param token The auth token
     * @return The connector offsets
     */
    @Get("{namespace}/connectors/{connector}/offsets")
    HttpResponse<List<Resource>> listConnectorOffsets(
            String namespace, String connector, @Header("Authorization") String token);

    /**
     * List all available connect clusters for vaulting.
     *
     * @param namespace The namespace
     * @return The list of connect clusters
     */
    @Get("{namespace}/connect-clusters/_/vaults")
    List<Resource> listAvailableVaultsConnectClusters(String namespace, @Header("Authorization") String token);

    /**
     * Vault a secret for a specific Kafka Connect Cluster.
     *
     * @param namespace The namespace
     * @param connectCluster The Kafka connect cluster to use for vaulting secret.
     * @param passwords The list of passwords to encrypt.
     * @return The list of VaultResult.
     */
    @Post("{namespace}/connect-clusters/{connectCluster}/vaults")
    List<Resource> vaultsOnConnectClusters(
            final String namespace,
            final String connectCluster,
            @Body List<String> passwords,
            @Header("Authorization") String token);
}
