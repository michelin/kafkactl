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
package com.michelin.kafkactl.command.apikey;

import com.michelin.kafkactl.hook.AuthenticatedHook;
import com.michelin.kafkactl.model.ApiKeyScope;
import com.michelin.kafkactl.model.Output;
import com.michelin.kafkactl.model.request.CreateApiKeyRequest;
import com.michelin.kafkactl.service.ResourceService;
import io.micronaut.core.annotation.ReflectiveAccess;
import jakarta.inject.Inject;
import java.time.LocalDate;
import java.util.Optional;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/** Create API key subcommand. */
@Command(
        name = "create",
        headerHeading = "@|bold Usage|@:",
        synopsisHeading = " ",
        descriptionHeading = "%n@|bold Description|@: ",
        description = "Create an API key for the current namespace. The secret is only displayed once.",
        optionListHeading = "%n@|bold Options|@:%n",
        commandListHeading = "%n@|bold Commands|@:%n",
        usageHelpAutoWidth = true)
public class ApiKeyCreate extends AuthenticatedHook {
    @Inject
    @ReflectiveAccess
    private ResourceService resourceService;

    @Option(
            names = {"--name"},
            required = true,
            description = "Display name of the API key.")
    public String name;

    @Option(
            names = {"--description"},
            description = "Description of the API key.")
    public String description;

    @Option(
            names = {"--expires-at"},
            description = "Last day the API key is valid, in UTC (yyyy-MM-dd).")
    public LocalDate expiresAt;

    @Option(
            names = {"--scope"},
            description = "Scope of the API key (${COMPLETION-CANDIDATES}).")
    public ApiKeyScope scope;

    @Option(
            names = {"-o", "--output"},
            description = "Output format (${COMPLETION-CANDIDATES}).",
            defaultValue = "table")
    public Output output;

    /**
     * Run the "api-key create" command.
     *
     * @return The command return code
     */
    @Override
    public Integer onAuthSuccess() {
        CreateApiKeyRequest request = new CreateApiKeyRequest(
                name,
                description,
                expiresAt,
                Optional.ofNullable(scope).map(ApiKeyScope::getValue).orElse(null));
        return resourceService.createApiKey(getNamespace(), request, output, commandSpec);
    }
}
