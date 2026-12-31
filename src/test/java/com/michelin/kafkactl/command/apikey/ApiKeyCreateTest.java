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

import static com.michelin.kafkactl.model.Output.TABLE;
import static com.michelin.kafkactl.model.Output.YAML;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.michelin.kafkactl.Kafkactl;
import com.michelin.kafkactl.model.request.CreateApiKeyRequest;
import com.michelin.kafkactl.property.KafkactlProperties;
import com.michelin.kafkactl.service.ConfigService;
import com.michelin.kafkactl.service.LoginService;
import com.michelin.kafkactl.service.ResourceService;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import picocli.CommandLine;

@ExtendWith(MockitoExtension.class)
class ApiKeyCreateTest {
    @Mock
    LoginService loginService;

    @Mock
    ResourceService resourceService;

    @Mock
    ConfigService configService;

    @Mock
    KafkactlProperties kafkactlProperties;

    @Mock
    Kafkactl kafkactl;

    @InjectMocks
    ApiKeyCreate apiKeyCreate;

    @Test
    void shouldReturnInvalidCurrentContext() {
        CommandLine cmd = new CommandLine(apiKeyCreate);
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        when(configService.getMissingCurrentContextProperty()).thenReturn(Optional.of("API"));

        int code = cmd.execute("--name", "myKey");
        assertEquals(1, code);
        assertTrue(sw.toString()
                .contains("No API set in the current context. "
                        + "Use \"kafkactl config use-context\" to set a valid context."));
    }

    @Test
    void shouldNotCreateWhenNotAuthenticated() {
        when(kafkactlProperties.getCurrentNamespace()).thenReturn("namespace");
        when(loginService.doAuthenticate(any(), anyBoolean())).thenReturn(false);

        CommandLine cmd = new CommandLine(apiKeyCreate);

        int code = cmd.execute("--name", "myKey");
        assertEquals(1, code);
    }

    @Test
    void shouldNotCreateWhenNameIsMissing() {
        CommandLine cmd = new CommandLine(apiKeyCreate);
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        int code = cmd.execute();
        assertEquals(2, code);
        assertTrue(sw.toString().contains("Missing required option: '--name=<name>'"));
    }

    @Test
    void shouldCreateApiKeyWithNameOnly() {
        when(loginService.doAuthenticate(any(), anyBoolean())).thenReturn(true);
        when(kafkactlProperties.getCurrentNamespace()).thenReturn("namespace");
        when(resourceService.createApiKey(any(), any(), any(), anyBoolean(), any()))
                .thenReturn(0);

        CommandLine cmd = new CommandLine(apiKeyCreate);

        int code = cmd.execute("--name", "myKey");
        assertEquals(0, code);
        verify(resourceService)
                .createApiKey(
                        "namespace",
                        new CreateApiKeyRequest("myKey", null, null, null),
                        TABLE,
                        false,
                        cmd.getCommandSpec());
    }

    @Test
    void shouldCreateApiKeyWithProvidedOptions() {
        when(loginService.doAuthenticate(any(), anyBoolean())).thenReturn(true);
        when(resourceService.createApiKey(any(), any(), any(), anyBoolean(), any()))
                .thenReturn(0);

        CommandLine cmd = new CommandLine(apiKeyCreate);

        int code = cmd.execute(
                "-n",
                "namespace",
                "--name",
                "myKey",
                "--description",
                "My key",
                "--expires-at",
                "2027-01-01",
                "--scope",
                "schema-registry",
                "-o",
                "yaml");
        assertEquals(0, code);
        verify(resourceService)
                .createApiKey(
                        "namespace",
                        new CreateApiKeyRequest("myKey", "My key", LocalDate.parse("2027-01-01"), "SchemaRegistry"),
                        YAML,
                        false,
                        cmd.getCommandSpec());
    }

    @Test
    void shouldCreateApiKeyInDryRunMode() {
        when(loginService.doAuthenticate(any(), anyBoolean())).thenReturn(true);
        when(kafkactlProperties.getCurrentNamespace()).thenReturn("namespace");
        when(resourceService.createApiKey(any(), any(), any(), anyBoolean(), any()))
                .thenReturn(0);

        CommandLine cmd = new CommandLine(apiKeyCreate);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        int code = cmd.execute("--name", "myKey", "--dry-run");
        assertEquals(0, code);
        assertTrue(sw.toString().contains("Dry run execution."));
        verify(resourceService)
                .createApiKey(
                        "namespace",
                        new CreateApiKeyRequest("myKey", null, null, null),
                        TABLE,
                        true,
                        cmd.getCommandSpec());
    }
}
