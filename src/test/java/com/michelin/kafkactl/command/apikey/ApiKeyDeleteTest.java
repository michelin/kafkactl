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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.michelin.kafkactl.Kafkactl;
import com.michelin.kafkactl.property.KafkactlProperties;
import com.michelin.kafkactl.service.ConfigService;
import com.michelin.kafkactl.service.LoginService;
import com.michelin.kafkactl.service.ResourceService;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import picocli.CommandLine;

@ExtendWith(MockitoExtension.class)
class ApiKeyDeleteTest {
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
    ApiKeyDelete apiKeyDelete;

    @Test
    void shouldNotDeleteApiKeysWhenInvalidCurrentContext() {
        CommandLine cmd = new CommandLine(apiKeyDelete);
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        when(configService.getMissingCurrentContextProperty()).thenReturn(Optional.of("API"));

        int code = cmd.execute("ABC123", "--execute");
        assertEquals(1, code);
        assertTrue(sw.toString()
                .contains("No API set in the current context. "
                        + "Use \"kafkactl config use-context\" to set a valid context."));
        verify(resourceService, never()).deleteApiKeys(any(), any(), anyBoolean(), any());
    }

    @Test
    void shouldNotDeleteApiKeysWhenNotAuthenticated() {
        when(kafkactlProperties.getCurrentNamespace()).thenReturn("namespace");
        when(loginService.doAuthenticate(any(), anyBoolean())).thenReturn(false);

        CommandLine cmd = new CommandLine(apiKeyDelete);

        int code = cmd.execute("ABC123", "--execute");
        assertEquals(1, code);
        verify(resourceService, never()).deleteApiKeys(any(), any(), anyBoolean(), any());
    }

    @Test
    void shouldNotDeleteApiKeysWhenNoApiKeyProvided() {
        CommandLine cmd = new CommandLine(apiKeyDelete);
        StringWriter sw = new StringWriter();
        cmd.setErr(new PrintWriter(sw));

        int code = cmd.execute("--execute");
        assertEquals(2, code);
        assertTrue(sw.toString().contains("Missing required parameter: '<apiKey>'"));
    }

    @Test
    void shouldNotDeleteApiKeysWhenNotConfirmed() {
        when(loginService.doAuthenticate(any(), anyBoolean())).thenReturn(true);
        when(kafkactlProperties.getCurrentNamespace()).thenReturn("namespace");

        CommandLine cmd = new CommandLine(apiKeyDelete);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        int code = cmd.execute("ABC*");
        assertEquals(0, code);
        assertTrue(sw.toString().contains("You are about to delete any API key matching \"ABC*\"."));
        assertTrue(sw.toString().contains("Applications using it will stop working."));
        assertTrue(sw.toString()
                .contains("Rerun the command with option --dry-run to see the API keys that will be deleted."));
        assertTrue(sw.toString().contains("Rerun the command with option --execute to execute this operation."));
        verify(resourceService, never()).deleteApiKeys(any(), any(), anyBoolean(), any());
    }

    @Test
    void shouldDeleteApiKeysWhenConfirmed() {
        when(loginService.doAuthenticate(any(), anyBoolean())).thenReturn(true);
        when(resourceService.deleteApiKeys(any(), any(), anyBoolean(), any())).thenReturn(0);

        CommandLine cmd = new CommandLine(apiKeyDelete);

        int code = cmd.execute("ABC123", "--execute", "-n", "namespace");
        assertEquals(0, code);
        verify(resourceService).deleteApiKeys("namespace", "ABC123", false, cmd.getCommandSpec());
    }

    @ParameterizedTest
    @ValueSource(strings = {"--dry-run", "--dry-run --execute"})
    void shouldNotPersistDeletionWhenDryRun(String options) {
        when(loginService.doAuthenticate(any(), anyBoolean())).thenReturn(true);
        when(kafkactlProperties.getCurrentNamespace()).thenReturn("namespace");
        when(resourceService.deleteApiKeys(any(), any(), anyBoolean(), any())).thenReturn(0);

        CommandLine cmd = new CommandLine(apiKeyDelete);
        StringWriter sw = new StringWriter();
        cmd.setOut(new PrintWriter(sw));

        int code = cmd.execute(("ABC* " + options).split(" "));
        assertEquals(0, code);
        assertTrue(sw.toString().contains("Dry run execution."));
        verify(resourceService).deleteApiKeys("namespace", "ABC*", true, cmd.getCommandSpec());
    }
}
