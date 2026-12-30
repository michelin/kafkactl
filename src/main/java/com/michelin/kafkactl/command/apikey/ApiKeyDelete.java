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

import com.michelin.kafkactl.hook.DryRunHook;
import com.michelin.kafkactl.service.ResourceService;
import io.micronaut.core.annotation.ReflectiveAccess;
import jakarta.inject.Inject;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/** Delete API key subcommand. */
@Command(
        name = "delete",
        headerHeading = "@|bold Usage|@:",
        synopsisHeading = " ",
        descriptionHeading = "%n@|bold Description|@: ",
        description = "Delete API keys of the current namespace.",
        parameterListHeading = "%n@|bold Parameters|@:%n",
        optionListHeading = "%n@|bold Options|@:%n",
        commandListHeading = "%n@|bold Commands|@:%n",
        usageHelpAutoWidth = true)
public class ApiKeyDelete extends DryRunHook {
    @Inject
    @ReflectiveAccess
    private ResourceService resourceService;

    @Parameters(description = "API key or wildcard matching API keys.", arity = "1")
    public String apiKey;

    @Option(
            names = {"--execute"},
            description = "This option is mandatory to delete API keys.")
    public boolean confirmed;

    /**
     * Run the "api-key delete" command.
     *
     * @return The command return code
     */
    @Override
    public Integer onAuthSuccess() {
        if (!confirmed && !dryRun) {
            commandSpec
                    .commandLine()
                    .getOut()
                    .println("You are about to delete any API key matching \"" + apiKey + "\".\n"
                            + "Applications using it will stop working.\n\n"
                            + "Rerun the command with option --dry-run to see the API keys that will be deleted.\n"
                            + "Rerun the command with option --execute to execute this operation.");
            return 0;
        }

        return resourceService.deleteApiKeys(getNamespace(), apiKey, dryRun, commandSpec);
    }
}
