<div align="center">

<img src=".readme/logo.svg" alt="Kafkactl"/>

# Kafkactl

[![GitHub Build](https://img.shields.io/github/actions/workflow/status/michelin/kafkactl/build.yml?branch=main&logo=github&style=for-the-badge)](https://img.shields.io/github/actions/workflow/status/michelin/kafkactl/build.yml)
[![GitHub release](https://img.shields.io/github/v/release/michelin/kafkactl?logo=github&style=for-the-badge)](https://github.com/michelin/kafkactl/releases)
[![GitHub Stars](https://img.shields.io/github/stars/michelin/kafkactl?logo=github&style=for-the-badge)](https://github.com/michelin/kafkactl)
[![Docker Pulls](https://img.shields.io/docker/pulls/michelin/kafkactl?label=Pulls&logo=docker&style=for-the-badge)](https://hub.docker.com/r/michelin/kafkactl/tags)
[![SonarCloud Coverage](https://img.shields.io/sonar/coverage/michelin_kafkactl?logo=sonarcloud&server=https%3A%2F%2Fsonarcloud.io&style=for-the-badge)](https://sonarcloud.io/component_measures?id=michelin_kafkactl&metric=coverage&view=list)
[![SonarCloud Tests](https://img.shields.io/sonar/tests/michelin_kafkactl/main?server=https%3A%2F%2Fsonarcloud.io&style=for-the-badge&logo=sonarcloud)](https://sonarcloud.io/component_measures?metric=tests&view=list&id=michelin_kafkactl)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg?logo=apache&style=for-the-badge)](https://opensource.org/licenses/Apache-2.0)

[Download](#download) • [Configuration](#configuration) • [Ns4Kafka](https://github.com/michelin/ns4kafka)

Command-line interface for Ns4Kafka.

Kafkactl enables the deployment of Kafka resources to Ns4Kafka using YAML descriptors.

</div>

## Table of Contents

* [Download](#download)
* [Configuration](#configuration)
  * [Contexts](#contexts)
    * [On-the-Fly Context Switching](#on-the-fly-context-switching)
  * [Authentication](#authentication)
  * [HTTP Client](#http-client)
    * [Timeout](#timeout)
    * [Retry](#retry)
* [Usage](#usage)
    * [Api Key](#api-key)
        * [Create](#create)
        * [List](#list)
    * [Api Resources](#api-resources)
    * [Apply](#apply)
    * [Auth](#auth)
        * [Info](#info)
        * [Renew](#renew)
    * [Completion](#completion)
    * [Config](#config)
        * [Current Context](#current-context)
        * [Get Contexts](#get-contexts)
        * [Use Context](#use-context)
    * [Connect Cluster](#connect-cluster)
        * [Vault](#vault)
    * [Connector](#connector)
        * [List Offsets](#list-offsets)
        * [Reset Offsets](#reset-offsets)
    * [Delete Records](#delete-records)
    * [Delete](#delete)
    * [Diff](#diff)
    * [Get](#get)
    * [Group](#group)
        * [Delete](#delete-1)
        * [List](#list-1)
    * [Import](#import)
    * [Reset Offsets](#reset-offsets-1)
    * [Reset Password](#reset-password)
    * [Subject Config](#subject-config)
      * [Delete](#delete-2)
      * [Update](#update)
* [Resources](#resources)
    * [User](#user)
        * [Topic](#topic)
        * [ACL](#acl)
        * [Connector](#connector-2)
        * [Connect Cluster](#connect-cluster-2)
        * [Kafka Streams](#kafka-streams)
        * [Schema](#schema-2)
            * [Local file](#local-file)
            * [Inline](#inline)
        * [Tableflow Topic](#tableflow-topic)
    * [Administrator](#administrator)
        * [Namespace](#namespace)
            * [Topic Validation Constraints](#topic-validation-constraints)
            * [Connector Validation Constraints](#connector-validation-constraints)
            * [Tableflow Topic Validation Constraints](#tableflow-topic-validation-constraints)
            * [Validation Constraint Types](#validation-constraint-types)
                * [Range](#range)
                * [ValidList](#validlist)
                * [ValidString](#validstring)
                * [NonEmptyString](#nonemptystring)
                * [ContainsList](#containslist)
                * [RegexPattern](#regexpattern)
                * [CompositeValidator](#compositevalidator)
        * [ACL Owner-Typed](#acl-owner-typed)
        * [Role Binding](#role-binding)
        * [Quota](#quota)
* [CI/CD](#cicd)
* [Contribution](#contribution)

## Download

You can download Kafkactl from the [GitHub releases page](https://github.com/michelin/kafkactl/releases). It is available in the following formats:

- JAR (requires Java 25)
- Windows
- Linux AMD64 (statically linked with Musl)
- Linux ARM64
- MacOS

Additionally, Docker images are available on [Docker Hub](https://hub.docker.com/repository/docker/michelin/kafkactl):

- The `kafkactl:<version>` images contains Kafkactl as a JAR.
- The `kafkactl:<version>-native` images contains Kafkactl as a native binary.

## Configuration

### Contexts

To use Kafkactl, you need to define three variables:

- The URL of Ns4Kafka
- Your namespace
- Your security token (e.g., a GitLab token)

These variables can be defined in a dedicated configuration file `.kafkactl/config.yml`.

- Windows: `C:\Users\Name\.kafkactl\config.yml`
- Linux: `~/.kafkactl/config.yml`

It is possible to override this default location by setting the **KAFKACTL_CONFIG** environment variable:

```console
KAFKACTL_CONFIG=C:\AnotherDirectory\config.yml
KAFKACTL_CONFIG=/anotherDirectory/config.yml
```

Fill the `config.yml` file with the following content:

```yaml
kafkactl:
  contexts:
    - name: dev
      context:
        api: https://ns4kafka-dev-api.domain.com
        user-token: gitLabToken
        namespace: myNamespace
    - name: prod
      context:
        api: https://ns4kafka-prod-api.domain.com
        user-token: gitLabToken
        namespace: myNamespace
```

For each context, define your token and your namespace.

To check all available contexts, use the following command:

```command
kafkactl config get-contexts
```

To set yourself on a given context, use the following command:

```command
kafkactl config use-context dev
```

To check your current context, use the following command:

```command
kafkactl config current-context
```

#### On-the-Fly Context Switching

Contextual commands support the `--context` or `-c` option, which allows you to override the current context for a single command, without persisting the change to the configuration file.

```command
kafkactl get all -c dev
kafkactl get topics --context prod
```

### Authentication

Kafkactl supports only Bearer JWT authentication. It requires a token to be set in the `user-token` field of the context
within the `config.yml` file.

- [GitLab](https://github.com/michelin/ns4kafka?tab=readme-ov-file#gitlab): A personal access token can be used.
- [Local Users](https://github.com/michelin/ns4kafka?tab=readme-ov-file#local-users): The local user's password must be
  used as the token. The username should be set to `gitlab` in the
  Ns4Kafka configuration.

Upon successful authentication, a JWT token signed by Ns4Kafka is stored in the `~/.kafkactl` directory.

### HTTP Client

Kafkactl uses an HTTP client to communicate with the Ns4Kafka API.

##### Timeout

HTTP client timeouts can be configured using the following properties:

```yaml
micronaut:
  http:
    client:
      connect-timeout: '60s'
      read-idle-timeout: '60s'
      read-timeout: '60s'
```

Timeouts are set to 60 seconds by default, which is suitable to allow the Ns4Kafka server to perform retries if needed.

##### Retry

The Kafkactl HTTP client is configured to retry requests in case of errors. The retry behavior is controlled by the following properties:

```yaml
kafkactl:
  retry:
    attempt: '5'
    delay: '2s'
    multiplier: '2.0'
```

## Usage

```console
Usage: kafkactl [-hV] [COMMAND]

Description: These are common Kafkactl commands.

Options:
  -h, --help      Show this help message and exit.
  -V, --version   Print version information and exit.

Commands:
  api-key          Interact with Confluent Cloud API keys.
  api-resources    Print the supported API resources on the server.
  apply            Create or update a resource.
  auth             Interact with authentication.
  completion       Generate shell completion scripts
  config           Manage configuration.
  connect-cluster  Interact with connect clusters.
  connector        Interact with connectors.
  delete-records   Delete all records within a topic.
  delete           Delete a resource.
  diff             Get differences between a new resource and a old resource.
  get              Get resources by resource type.
  group            Interact with consumer groups.
  import           Import non-synchronized resources.
  reset-offsets    Reset consumer group offsets.
  reset-password   Reset a Kafka password.
  subject-config   Interact with subjects config.
```

### Api Key

The `api-key` command allows you to interact with Confluent Cloud API keys.

```console
Usage: kafkactl api-key [-h] COMMAND

Description: Interact with Confluent Cloud API keys.

Options:
  -h, --help   Show this help message and exit.

Commands:
  create  Create a Confluent Cloud API key.
  delete  Delete a Confluent Cloud API key.
  list    List all Confluent Cloud API keys.
```

#### Create

The `create` command allows you to create a Confluent Cloud API key.

```console
Usage: kafkactl api-key create [-hv] [--dry-run] [-c=<optionalContext>] [--description=<description>] [--expires-at=<expiresAt>] [-n=<optionalNamespace>] --name=<name> [-o=<output>] [--scope=<scope>]

Description: Create a Confluent Cloud API key.

Options:
  -c, --context=<optionalContext>
                          Override context defined in config.
      --description=<description>
                          Description of the API key.
      --dry-run           Does not persist resources. Validate only.
      --expires-at=<expiresAt>
                          Last day the API key is valid, in UTC (yyyy-MM-dd).
  -h, --help              Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                          Override namespace defined in config or YAML resources.
      --name=<name>       Display name of the API key.
  -o, --output=<output>   Output format (yaml, yml, table).
      --scope=<scope>     Scope of the API key (kafka-cluster, schema-registry, ksqldb, flink, tableflow, cloud, global).
  -v, --verbose           Enable the verbose mode.
```

Example(s):

```console
kafkactl api-key create --name myKey
kafkactl api-key create --name myKey --dry-run
kafkactl api-key create --name myTemporaryKey --description "My API key" --expires-at 2027-01-01
kafkactl api-key create --name myTableflowKey --scope tableflow
kafkactl api-key create --name mySchemaRegistryKey --scope schema-registry
```

#### Delete

The `delete` command allows you to delete a Confluent Cloud API key.

```console
Usage: kafkactl api-key delete [-hv] [--dry-run] [--execute] [-c=<optionalContext>] [-n=<optionalNamespace>] <apiKey>

Description: Delete a Confluent Cloud API key.

Parameters:
      <apiKey>    API key or wildcard matching API keys.

Options:
  -c, --context=<optionalContext>
                  Override context defined in config.
      --dry-run   Does not persist resources. Validate only.
      --execute   Mandatory to delete API keys.
  -h, --help      Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                  Override namespace defined in config or YAML resources.
  -v, --verbose   Enable the verbose mode.
```

Example(s):

```console
kafkactl api-key delete ABCDEFGHIJKLMNOP --execute
kafkactl api-key delete "ABC*" --dry-run
kafkactl api-key delete "ABC*" --execute
```

#### List

The `list` command allows you to list all Confluent Cloud API keys.

```console
Usage: kafkactl api-key list [-hv] [-c=<optionalContext>] [-n=<optionalNamespace>] [-o=<output>]

Description: List all Confluent Cloud API keys.

Options:
  -c, --context=<optionalContext>
                  Override context defined in config.
  -h, --help      Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                  Override namespace defined in config or YAML resources.
  -o, --output=<output>
                  Output format (table, yaml, yml).
  -v, --verbose   Enable the verbose mode.
```

Example(s):

```console
kafkactl api-key list
```

### Api Resources

The `api-resources` command allows you to check which resources can be accessed through the API.

```console
Usage: kafkactl api-resources [-hv] [-n=<optionalNamespace>]

Description: Print the supported API resources on the server.

Options:
  -h, --help      Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                  Override namespace defined in config or YAML resources.
  -v, --verbose   Enable the verbose mode.
```

Example(s):

```console
kafkactl api-resources
```

### Auth

The `auth` command allows you to interact with authentication.

```console
Usage: kafkactl auth [-h] COMMAND

Description: Interact with authentication.

Options:
  -h, --help   Show this help message and exit.

Commands:
  info   Get the JWT token information.
  renew  Renew the JWT token.
```

#### Info

The `info` command allows you to get the JWT token information.

```console
Usage: kafkactl auth info [-h] [-o=<output>]

Description: Get the JWT token information.

Options:
  -h, --help              Show this help message and exit.
  -o, --output=<output>   Output format (yaml, yml, table).
```

Example(s):

```console
kafkactl auth info
```

#### Renew

The `renew` command allows you to renew the JWT token.

```console
Usage: kafkactl auth renew [-hv]

Description: Renew the JWT token.

Options:
  -h, --help      Show this help message and exit.
  -v, --verbose   Enable the verbose mode.
```

Example(s):

```console
kafkactl auth renew
```

### Apply

The `apply` command allows you to deploy a resource.

```console
Usage: kafkactl apply [-hRv] [--dry-run] [-c=<optionalContext>] [-f=<file>] [-n=<optionalNamespace>]

Description: Create or update a resource.

Options:
  -c, --context=<optionalContext>
                      Override context defined in config.
      --dry-run       Does not persist resources. Validate only.
  -f, --file=<file>   YAML file or directory containing resources to apply.
  -h, --help          Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                      Override namespace defined in config or YAML resources.
  -R, --recursive     Search file recursively.
  -v, --verbose       Enable the verbose mode.
```

Example(s):

```console
kafkactl apply -f directoryOfResources
kafkactl apply -f resource.yml
```

The resources have to be described in YAML manifests.

### Completion

The `completion` command allows you to generate shell completion scripts for Bash and Zsh.

#### Requirements

- **Bash**: Version 4.0 or higher
    - On macOS, you may need to install Bash: `brew install bash`
    - Bash completion package: `brew install bash-completion@2` (macOS) or `apt install bash-completion` (Ubuntu/Debian)
- **Zsh**: Works with default Zsh installation
- **Kafkactl**: Must be installed and accessible in your PATH

#### Setup

Enable completion in your shell as follows:

```bash
# For Bash - add to ~/.bashrc
source <(kafkactl completion)

# For Zsh - add to ~/.zshrc
autoload -U +X compinit && compinit
autoload -U +X bashcompinit && bashcompinit
source <(kafkactl completion)
```

Reload your shell:

```bash
source ~/.bashrc  # or source ~/.zshrc for zsh
```

Completion should be available immediately:

```bash
kafkactl <TAB>
```

This works for the JAR version (wrapped as a binary, see the [Picocli documentation](https://picocli.info/autocomplete.html#_create_command)), as well as for Linux and macOS versions of Kafkactl.

### Config

The `config` command allows you to manage your Kafka contexts.

```console
Usage: kafkactl config [-h] COMMAND

Description: Manage configuration.

Options:
  -h, --help   Show this help message and exit.

Commands:
  get-contexts     Get all contexts.
  use-context      Use a context.
  current-context  Get the current context.
```

#### Current Context

The `current-context` command allows you to check the current context.

```console
Usage: kafkactl config current-context [-hu]

Description: Get the current context.

Options:
  -h, --help            Show this help message and exit.
  -u, --unmask-tokens   Unmask tokens.
```

Example(s):

```console
kafkactl config current-context
```

#### Get Contexts

The `get-contexts` command allows you to list all the contexts defined in your configuration file.

```console
Usage: kafkactl config get-contexts [-hu]

Description: Get all contexts.

Options:
  -h, --help            Show this help message and exit.
  -u, --unmask-tokens   Unmask tokens.
```

Example(s):

```console
kafkactl config get-contexts
```

#### Use Context

The `use-context` command allows you to switch to a different context.

```console
Usage: kafkactl config use-context [-h] <context>

Description: Use a context.

Parameters:
      <context>   Context to use.

Options:
  -h, --help      Show this help message and exit.
```

Example(s):

```console
kafkactl config use-context local
```

### Connect Cluster

The `connect-cluster` command allows you to interact with Kafka Connect clusters.

```console
Usage: kafkactl connect-cluster [-h] [COMMAND]

Description: Interact with connect clusters.

Options:
  -h, --help   Show this help message and exit.

Commands:
  vault  Vault secrets for a connect cluster.
```

#### Vault

The `vault` command allows you to vault sensitive connector configuration.

```console
Usage: kafkactl connect-cluster vault [-hv] [-c=<optionalContext>] [-n=<optionalNamespace>] <connectClusterName> [<secrets>...]

Description: Vault secrets for a connect cluster.

Parameters:
      <connectClusterName>   Connect cluster name that will vault the secrets.
      [<secrets>...]         Secrets to vaults separated by space.

Options:
  -c, --context=<optionalContext>
                             Override context defined in config.
  -h, --help                 Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                             Override namespace defined in config or YAML resources.
  -v, --verbose              Enable the verbose mode.
```

- `connectClusterName`: Specifies the name of a Connect cluster to use to vault sensitive connector configuration.
- `secrets`: Specifies the clear text to encrypt. You can specify one or more secrets as command arguments.

Example(s):

```console
kafkactl connect-cluster vault
kafkactl connect-cluster vault myConnectCluster someClearText
```

### Connector

The `connector` command allows you to interact with Kafka Connect connectors.

```console
Usage: kafkactl connector [-hv] [-c=<optionalContext>] [-n=<optionalNamespace>] [COMMAND]

Description: Interact with connectors.

Parameters:
  <action>          Action to perform (pause, resume, restart, stop).
      <connectors>...   Connector names separated by space or "all" for all connectors.

Options:
  -c, --context=<optionalContext>
                        Override context defined in config.
  -h, --help            Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                        Override namespace defined in config or YAML resources.
  -v, --verbose         Enable the verbose mode.

Commands:
  list-offsets   List connector offsets.
  reset-offsets  Reset connector offsets.
```

- `action`: Specifies the action to execute, which can be `pause`, `resume`, `restart`, `stop`.
- `connectors`: Specifies the list of connector names separated by space or "all" for all connectors.

Example(s):

```console
kafkactl connector pause myConnector
kafkactl connector resume myConnector
kafkactl connector restart myConnector
kafkactl connector stop myConnector
```

#### List Offsets

The `list-offsets` command allows you to list the offsets of one or more connectors.

```console
Usage: kafkactl connector list-offsets [-hv] [-c=<optionalContext>] [-n=<optionalNamespace>] <connectors>...

Description: List connector offsets.

Parameters:
      <connectors>...   Connector names separated by space or "all" for all connectors.

Options:
  -c, --context=<optionalContext>
                        Override context defined in config.
  -h, --help            Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                        Override namespace defined in config or YAML resources.
  -v, --verbose         Enable the verbose mode.
```

Example(s):

```console
kafkactl connector list-offsets myConnector
kafkactl connector list-offsets all
```

#### Reset Offsets

The `reset-offsets` command allows you to fully resets the offsets of a connector.

```console
Usage: kafkactl connector reset-offsets [-hv] [-c=<optionalContext>] [-n=<optionalNamespace>] <connectors>...

Description: Reset connector offsets.

Parameters:
      <connectors>...   Connector names separated by space or "all" for all connectors.

Options:
  -c, --context=<optionalContext>
                        Override context defined in config.
  -h, --help            Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                        Override namespace defined in config or YAML resources.
  -v, --verbose         Enable the verbose mode.
```

Example(s):

```console
kafkactl connector reset-offsets myConnector
kafkactl connector reset-offsets all
```

### Delete Records

The `delete-records` command allows you to delete all records within "delete" typed topics.

```console
Usage: kafkactl delete-records [-hv] [--dry-run] [-c=<optionalContext>] [-n=<optionalNamespace>] <topic>

Description: Delete all records within a topic.

Parameters:
      <topic>     Name of the topic.

Options:
  -c, --context=<optionalContext>
                  Override context defined in config.
      --dry-run   Does not persist resources. Validate only.
  -h, --help      Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                  Override namespace defined in config or YAML resources.
  -v, --verbose   Enable the verbose mode.
```

Example(s):

```console
kafkactl delete-records myTopic
```

### Delete

The `delete` command allows you to delete a resource.

Please note that the resources are deleted instantly and cannot be recovered once deleted. Any data or access associated
with the resource is permanently lost.

```console
Usage: kafkactl delete [-hv] [--dry-run] [--force] [--cascade] [-n=<optionalNamespace>] ([<resourceType> <name> [-V[=<version>]]] | [[-f=<file>] [-R]])
Description: Delete a resource.

Parameters:
      <resourceType>   Resource type.
      <resourceName>   Resource name or wildcard matching resource names.

Options:
  -c, --context=<optionalContext>
                       Override context defined in config.
      --cascade        Cascade delete related connectors from Ns4Kafka. Only for connect cluster.
      --dry-run        Does not persist resources. Validate only.
      --execute        Mandatory to delete resources with wildcard.
  -f, --file=<file>    YAML file or directory containing resources to delete.
      --force          Force deletion for supported resources such as connect clusters and connectors.
  -h, --help           Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                       Override namespace defined in config or YAML resources.
  -R, --recursive      Search file recursively.
  -v, --verbose        Enable the verbose mode.
  -V, --version[=<version>]
                       Version to delete. Only with schema resource and name parameter.
```

Example(s):

```console
kafkactl delete -f directoryOfResources
kafkactl delete -f resource.yml
kafkactl delete topic myTopic
kafkactl delete connector myConnector --force
kafkactl delete connect-cluster myConnectCluster --force
kafkactl delete connect-cluster myConnectCluster --cascade
kafkactl delete connect-cluster myConnectCluster --cascade --force
kafkactl delete topic *-test
kafkactl delete schema *
kafkactl delete schema mySchema -V latest
```

### Diff

The `diff` command allows you to compare a new YAML descriptor with the current one deployed in Ns4Kafka, allowing you
to easily identify any differences.

```console
Usage: kafkactl diff [-hRv] [-c=<optionalContext>] [-f=<file>] [-n=<optionalNamespace>] [--ignore-fields=<ignoreFields>[,<ignoreFields>...]]...

Description: Get differences between a new resource and a old resource.

Options:
  -c, --context=<optionalContext>
                      Override context defined in config.
  -f, --file=<file>   YAML file or directory containing resources to compare.
  -h, --help          Show this help message and exit.
      --ignore-fields=<ignoreFields>[,<ignoreFields>...]
                      Comma-separated list of YAML paths to ignore (e.g., metadata.labels.creationDateTime)
  -n, --namespace=<optionalNamespace>
                      Override namespace defined in config or YAML resources.
  -R, --recursive     Search file recursively.
  -v, --verbose       Enable the verbose mode.
```

Example(s):

```console
kafkactl diff -f resource.yml
kafkactl diff -f resource.yml --ignore-fields metadata.labels
kafkactl diff -f resource.yml --ignore-fields spec.replicationFactor,spec.partitions
```

### Get

The `get` command allows you to retrieve information about one or multiple resources.

```console
Usage: kafkactl get [-hv] [--search[=<String=String>[,<String=String>...]]]... [-c=<optionalContext>] [-n=<optionalNamespace>] [-o=<output>] <resourceType> [<resourceName>]

Description: Get resources by resource type.

Parameters:
      <resourceType>      Resource type or 'all' to display resources of all types.
      [<resourceName>]    Resource name or wildcard matching resource names.

Options:
  -c, --context=<optionalContext>
                          Override context defined in config.
  -h, --help              Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                          Override namespace defined in config or YAML resources.
  -o, --output=<output>   Output format (yaml, yml, table).
      --search[=<String=String>[,<String=String>...]]
                          Search resources based on parameters.
  -v, --verbose           Enable the verbose mode.
```

- `resourceType`: Specifies one of the managed resources: `topic`, `connector`, `acl`, `schema`, `stream`
  or `all` to fetch all the resources.
- `resourceName`: Specifies the name of the resource to consult.

Example(s):

```console
kafkactl get all
kafkactl get topic
kafkactl get topic myTopic
kafkactl get topic myTopic-test?
kafkactl get connector *jdbc-*
kafkactl get schema mySchema
kafkactl get schema *-value
```

Administrators can filter namespace resources using the `--search` option, which currently only supports search on
namespace topics.

When querying multiple schemas, detailed information is omitted from the results, for performance reasons.

Example(s):

```console
kafkactl get namespace --search topic=myTopic
```

### Group

The `group` command allows you to interact with consumer groups.

```console
Usage: kafkactl group [-h] COMMAND

Description: Interact with consumer groups.

Options:
  -h, --help   Show this help message and exit.

Commands:
  list    List all consumer groups.
  delete  Delete a consumer group.
```

#### Delete

The `delete` command allows you to delete a consumer group.

```console
Usage: kafkactl group delete [-hv] [--dry-run] [-c=<optionalContext>] [-n=<optionalNamespace>] <group>

Description: Delete a consumer group.

Parameters:
      <group>     Consumer group name.

Options:
  -c, --context=<optionalContext>
                  Override context defined in config.
      --dry-run   Does not persist resources. Validate only.
  -h, --help      Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                  Override namespace defined in config or YAML resources.
  -v, --verbose   Enable the verbose mode.
```

Example(s):

```console
kafkactl group delete myConsumerGroup
```

#### List

The `list` command allows you to list the consumer groups owned by the current namespace.

```console
Usage: kafkactl group list [-ehv] [-c=<optionalContext>] [-n=<optionalNamespace>] [-o=<output>]

Description: List all consumer groups.

Options:
  -c, --context=<optionalContext>
                  Override context defined in config.
  -e, --external  List all consumer groups consuming topics owned by the current namespace.
  -h, --help      Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                  Override namespace defined in config or YAML resources.
  -o, --output=<output>
                  Output format (table, yaml, yml).
  -v, --verbose   Enable the verbose mode.
```

Example(s):

```console
kafkactl group list
kafkactl group list -o yaml
kafkactl group list --external
```

### Import

The `import` command allows you to import unsynchronized resources between Ns4Kafka and the Kafka broker/Kafka Connect
cluster.

```console
Usage: kafkactl import [-hv] [--dry-run] [-c=<optionalContext>] [-n=<optionalNamespace>] <resourceType> [<resourceName>]

Description: Import non-synchronized resources.

Parameters:
      <resourceType>     Resource type.
      [<resourceName>]   Resource name or wildcard matching resource names.

Options:
  -c, --context=<optionalContext>
                         Override context defined in config.
      --dry-run          Does not persist resources. Validate only.
  -h, --help             Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                         Override namespace defined in config or YAML resources.
  -v, --verbose          Enable the verbose mode.
```

- `resourceType`: Specifies the type of resource that you want to import, which can be either `topics`
  or `connectors`.
- `resourceName`: Specifies the name of the resource to import.

Example(s):

```console
kafkactl import topics
kafkactl import topic myTopicName
kafkactl import connectors
kafkactl import connector myConnectorName
```

### Reset Offsets

The `reset-offsets` command allows you to reset the offsets of consumer groups and topics.

```console
Usage: kafkactl reset-offsets [-hv] [--dry-run] [-c=<optionalContext>] --group=<group> [-n=<optionalNamespace>] (--topic=<topic> | --all-topics) (--to-earliest | --to-latest |
                        --to-datetime=<datetime> | --shift-by=<shiftBy> | --by-duration=<duration> | --to-offset=<offset>)

Description: Reset consumer group offsets.

Options:
      --all-topics           All topics.
      --by-duration=<duration>
                             Shift offset by a duration format (PnDTnHnMnS).
  -c, --context=<optionalContext>
                             Override context defined in config.
      --dry-run              Does not persist resources. Validate only.
      --group=<group>        Consumer group name.
  -h, --help                 Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                             Override namespace defined in config or YAML resources.
      --shift-by=<shiftBy>   Shift offset by a number. Negative to reprocess or positive to skip.
      --to-datetime=<datetime>
                             Set offset to a specific ISO8601 date time with time zone (yyyy-MM-ddTHH:mm:ssZ).
      --to-earliest          Set offset to its earliest value (reprocess all).
      --to-latest            Set offset to its latest value (skip all).
      --to-offset=<offset>   Set offset to a specific index.
      --topic=<topic>        Topic name or topic:partition.
  -v, --verbose              Enable the verbose mode.
```

- `--group`: Specifies one of your consumer groups to reset.
- `--topic/--all-topics`: Specifies a given topic or all the topics to reset.
- `method`: Specifies the reset method, which can
  be `--to-earliest`, `--to-latest`, `--to-offset`, `--to-datetime`, `--shift-by`.

Example(s):

```console
kafkactl reset-offsets --group myConsumerGroup --topic myTopic --to-earliest
```

### Reset Password

The `reset-password` command allows you to reset the password of a user.

```console
Usage: kafkactl reset-password [-hv] [--execute] [-c=<optionalContext>] [-n=<optionalNamespace>] [-o=<output>] <user>

Description: Reset a Kafka password.

Parameters:
      <user>              The user to reset password.

Options:
  -c, --context=<optionalContext>
                          Override context defined in config.
      --execute           Mandatory to change the password.
  -h, --help              Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                          Override namespace defined in config or YAML resources.
  -o, --output=<output>   Output format (yaml, yml, table).
  -v, --verbose           Enable the verbose mode.
```

Example(s):

```console
kafkactl reset-password myUser
```

### Subject Config

The `subject-config` command allows you to interact with subjects config, including compatibility and alias.

```console
Usage: kafkactl subject-config [-h] COMMAND

Description: Interact with subjects config.

Options:
  -h, --help   Show this help message and exit.

Commands:
  delete  Delete subject config.
  update  Update subject config.
```

#### Delete

The `delete` command allows you to delete a subject config.

```console
Usage: kafkactl subject-config delete [-hv] [-c=<optionalContext>] [-n=<optionalNamespace>] <subject>

Description: Delete subject config.

Parameters:
      <subject>   Subject name.

Options:
  -c, --context=<optionalContext>
                  Override context defined in config.
  -h, --help      Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                  Override namespace defined in config or YAML resources.
  -v, --verbose   Enable the verbose mode.
```

Example(s):

```console
kafkactl subject-config delete mySubject-value
```

#### Update

The `update` command allows you to update a subject config.

```console
Usage: kafkactl subject-config update [-hv] [--alias=<alias>] [-c=<optionalContext>] [--compatibility=<compatibility>] [-n=<optionalNamespace>] <subject>

Description: Update subject config.

Parameters:
      <subject>         Subject name.

Options:
      --alias=<alias>   Alias to set.
  -c, --context=<optionalContext>
                        Override context defined in config.
      --compatibility=<compatibility>
                        Compatibility to set (backward, backward-transitive, forward, forward-transitive, full, full-transitive, none).
  -h, --help            Show this help message and exit.
  -n, --namespace=<optionalNamespace>
                        Override namespace defined in config or YAML resources.
  -v, --verbose         Enable the verbose mode.
```

Example(s):

```console
kafkactl subject-config update mySubject-value --compatibility forward
kafkactl subject-config update mySubject-value --alias mySubject2-value
kafkactl subject-config update mySubject-value --compatibility forward --alias mySubject2-value
```

## Resources

### User

This is the list of resources a simple Ns4Kafka user can manage.

#### Topic

```yaml
---
apiVersion: v1
kind: Topic
metadata:
  name: myPrefix.topic
spec:
  replicationFactor: 3
  partitions: 3
  configs:
    min.insync.replicas: '2'
    cleanup.policy: delete
    retention.ms: '60000'
  tags:
    - tag1
    - tag2
    - tag3
  description: "myDescription"
```

- `metadata.name`: Topic name. Must be part of your allowed ACLs.
- `spec.replicationFactor`: Number of replicas. Validated against the topic validation rules associated with your
  namespace. Cannot be modified once the topic is created.
- `spec.partitions`: Number of partitions. Validated against the topic validation rules associated with your namespace.
  Cannot be modified once the topic is created.
- `spec.configs`: Topic configuration. Validated against the topic validation rules associated with your namespace.
- `spec.tags`: List of tags associated with the topic.

#### ACL

The `AccessControlEntry` grant permissions to other namespaces on your owned resources.

An ACL is identified by its name and associated namespace.
A namespace can have _n_ ACLs granted to another namespace.

```yaml
---
apiVersion: v1
kind: AccessControlEntry
metadata:
  name: acl-topic-a-b
  namespace: myNamespace
spec:
  resourceType: TOPIC
  resource: abc.
  resourcePatternType: PREFIXED
  permission: READ
  grantedTo: anotherNamespace
```

- `spec.resourceType`: Resource type to grant the ACL on. Can be `TOPIC` or `CONNECT_CLUSTER`.
- `spec.resourcePatternType`: Resource pattern type. Can be `PREFIXED` or `LITERAL`.
- `spec.permission`: Permission to grant. Can be `READ` or `WRITE`.
- `spec.grantedTo`: Namespace to grant the ACL to. Must be on the same Kafka cluster as yours.
- `spec.resource`: Resource to grant the ACL on. Must be any "sub-resource" that you own. For example, if you own the
  prefix "abc.", you can grant READ or WRITE access to:
    - The whole prefix: "abc."
    - A sub prefix: "abc.subprefix"
    - A literal topic name: "abc.myTopic"

<h4 id="connector-2">Connector</h4>

```yaml
---
apiVersion: v1
kind: Connector
metadata:
  name: myPrefix.myConnector
spec:
  connectCluster: myConnectCluster
  initialState: STOPPED
  config:
    connector.class: myConnectorClass
    tasks.max: '1'
    topics: myPrefix.myTopic
    file: /tmp/output.out
    consumer.override.sasl.jaas.config: o.a.k.s.s.ScramLoginModule required username="<user>" password="<password>";
```

- `spec.connectCluster`: Kafka Connect cluster to deploy the connector on. Must be authorized in your namespace,
  self-deployed by you, or one you have been granted access to.
- `spec.initialState`: Initial state of the connector. Can be `RUNNING` (default), `PAUSED` or `STOPPED`. Only applied at
  creation.
- `spec.config`: Connector configuration. Validated against the connect validation rules associated with your namespace.

<h4 id="connect-cluster-2">Connect Cluster</h4>

The `Connect Cluster` resource declares a Connect cluster that has been self-deployed, so namespaces are autonomous to
deploy connectors on it without any Ns4Kafka outage.

```yaml
---
apiVersion: v1
kind: ConnectCluster
metadata:
  name: myPrefix.myConnectCluster
spec:
  url: http://localhost:8083
  username: myUsername
  password: myPassword
  aes256Key: myKey
  aes256Salt: mySalt
  aes256Format: "%s"
```

- `metadata.name`: Connect cluster name. Must not collide with the name of a Connect cluster declared in the Ns4Kafka
  configuration.
- `spec.aes256Key` and `spec.aes256Salt`: AES256 key and salt used to encrypt connector-sensitive configuration, if
  needed. Use the
  [AES256 Config Provider](https://github.com/michelin/michelin-connect-plugins/blob/main/doc/config-providers/aes256-config-provider.md)
  to encrypt it (such as username, password, etc.) at rest and let your Connect cluster decrypt it by itself.
- `spec.aes256Format`: AES256 format used to display encrypted connector-sensitive configuration, if needed.
  Default: `"${aes256:%s}"`.
- Owners of Connect clusters can authorize other namespaces to deploy connectors on their Connect clusters by giving an
  ACL with the WRITE permission to the grantees.

#### Kafka Streams

The `Kafka Streams` resource grants the necessary ACLs for your Kafka Streams to work properly if you have internal
topics.

```yaml
---
apiVersion: v1
kind: KafkaStream
metadata:
  name: myKafkaStreamsApplicationId
```

- `metadata.name`: Kafka Streams application name. Must correspond to your Kafka Streams `application.id`.

<h4 id="schema-2">Schema</h4>

The `Schema` resource allows you to declare subjects for your schemas. You can either reference a local `avsc` file
with `spec.schemaFile`, or define your schema directly inline with `spec.schema`.

- `metadata.name`: Subject name in the Schema Registry. Must follow a naming strategy allowed at the namespace level,
  which can be `TopicNameStrategy`, `RecordNameStrategy`, or `TopicRecordNameStrategy`.

##### Local file

```yml
---
apiVersion: v1
kind: Schema
metadata:
  name: myPrefix.topic-value # your subject name
spec:
  schemaFile: schemas/topic.avsc # relative to kafkactl binary
```

##### Inline

```yml
---
apiVersion: v1
kind: Schema
metadata:
  name: myPrefix.topic-value
spec:
  schema: |
    {
      "type": "long"
    }
```

##### Reference

If your schema references a type that is already stored in the Schema Registry, you can do the following:

```yml
---
apiVersion: v1
kind: Schema
metadata:
  name: myPrefix.topic-value
spec:
  schema: |
    {
      "type": "record",
      "namespace": "com.schema.avro",
      "name": "Client",
      "fields": [
        {
          "name": "name",
          "type": "string"
        },
        {
          "name": "address",
          "type": "com.schema.avro.Address"
        }
      ]
    }
  references:
    - name: com.schema.avro.Address
      subject: commons.address-value
      version: 1
```

This example assumes that a subject named `commons.address-value` with version 1 is already available in the Schema
Registry.

Your schema's ACLs are the same as your topic's ACLs. If you are allowed to create a topic `myPrefix.topic`, then you
are automatically allowed to create the subjects `myPrefix.topic-key` and `myPrefix.topic-value`.

#### Tableflow Topic

The `TableflowTopic` resource enables
[Confluent Tableflow](https://docs.confluent.io/cloud/current/topics/tableflow/overview.html) on an existing topic to
materialize it as tables. It is only available on Confluent Cloud clusters configured for Tableflow.

```yaml
---
apiVersion: v1
kind: TableflowTopic
metadata:
  name: myPrefix.topic
spec:
  tableFormats:
    - ICEBERG
  storage:
    kind: Managed
  retentionMs: 604800000
  errorHandlingMode: LOG
  errorTopic: myPrefix.topic-errors
```

- `metadata.name`: Topic name. Must be an existing topic owned by your namespace.
- `spec.tableFormats`: Table formats. Can be `ICEBERG` and/or `DELTA`.
- `spec.storage.kind`: Storage kind. Can only be `Managed`.
- `spec.retentionMs`: Snapshot retention in milliseconds. Minimum one day. Default: seven days.
- `spec.errorHandlingMode`: Handling of records that fail materialization. Can be:
  - `SUSPEND` (default) suspends materialization.
  - `SKIP` skips the records.
  - `LOG` sends the records to `spec.errorTopic`.
- `spec.errorTopic`: Topic receiving failed records. Must be an existing topic owned by your namespace. Required with
  `LOG`.

### Administrator

Here is the list of resources a Ns4Kafka administrator can manage.

#### Namespace

The `Namespace` resource is the core of Ns4Kafka.

A namespace, identified by its name, is unique within Ns4Kafka across all managed Kafka clusters. Once created for a managed Kafka cluster, it cannot be moved to another cluster.

```yml
---
apiVersion: v1
kind: Namespace
metadata:
  name: myNamespace
  cluster: myCluster
  labels:
    contacts: namespace.owner@example.com
    support-group: NAMESPACE-LDAP-GROUP
spec:
  kafkaUser: kafkaServiceAccount
  permissionMode: ACL
  protectionEnabled: false
  transactionsEnabled: true
  subjectNameStrategies:
  - "TopicNameStrategy"
  - "RecordNameStrategy"
  - "TopicRecordNameStrategy"
  apiKeyScopes:
  - "KafkaCluster"
  - "Tableflow"
  connectClusters:
  - myConnectCluster
  topicValidator:
    validationConstraints:
      partitions:
        validation-type: Range
        min: 1
        max: 6
      replication.factor:
        validation-type: Range
        min: 3
        max: 3
      min.insync.replicas:
        validation-type: Range
        min: 2
        max: 2
      retention.ms:
        optional: true
        validation-type: Range
        min: 60000
        max: 604800000
      cleanup.policy:
        validation-type: ValidList
        validStrings:
          - delete
          - compact
  connectValidator:
    validationConstraints:
      key.converter:
        validation-type: NonEmptyString
      value.converter:
        validation-type: NonEmptyString
      connector.class:
        validation-type: ValidString
        validStrings:
          - io.confluent.connect.jdbc.JdbcSinkConnector
          - io.confluent.connect.jdbc.JdbcSourceConnector
    sourceValidationConstraints:
      producer.override.sasl.jaas.config:
        validation-type: NonEmptyString
    sinkValidationConstraints:
      consumer.override.sasl.jaas.config:
        validation-type: NonEmptyString
    classValidationConstraints:
      io.confluent.connect.jdbc.JdbcSourceConnector:
        db.timezone:
          validation-type: NonEmptyString
      io.confluent.connect.jdbc.JdbcSinkConnector:
        db.timezone:
          validation-type: NonEmptyString
  tableflowTopicValidator:
    validationConstraints:
      tableFormats:
        validation-type: ValidList
        validStrings:
          - ICEBERG
          - DELTA
      storage.kind:
        validation-type: ValidString
        validStrings:
          - Managed
```

- `metadata.cluster`: Kafka cluster name. Must be a cluster defined in the Ns4Kafka configuration.
- `metadata.labels.support-group`: LDAP group whose members can access the namespace resources in AKHQ.
- `spec.kafkaUser`: Kafka principal. Can be a Confluent Cloud service account ID, a Confluent Cloud identity pool ID, or
  an Apache Kafka user name (e.g. a SASL/SCRAM user). Used to create ACLs or role bindings.
- `spec.permissionMode`: Kind of permissions created for the namespace. Can be `ACL` for [Kafka ACLs](https://kafka.apache.org/43/security/authorization-and-acls), or `RBAC` for [Confluent Cloud role bindings](https://docs.confluent.io/cloud/current/security/access-control/rbac/overview.html).
  Public ACLs always remain Kafka ACLs. Switching mode keeps the existing permissions.
- `spec.apiKeyScopes`: Scopes allowed when creating Confluent Cloud API keys for the namespace. Can be
  `KafkaCluster`, `SchemaRegistry`, `KsqlDB`, `Flink`, `Tableflow`, `Cloud` and `Global`. Default: `KafkaCluster`.
- `spec.protectionEnabled`: Whether the namespace is protected. Protected namespaces cannot grant public ACLs or grant
  ACLs to public namespaces, and can only consume or produce records in protected namespace resources. Default: `false`.
- `spec.transactionsEnabled`: Whether transactions are allowed for the namespace. If enabled, the transactional ID ACLs
  are created based on GROUP ACLs. Default: `true`.
- `spec.subjectNameStrategies`: Subject name strategies allowed for schemas in the namespace. Can be
  `TopicNameStrategy`, `RecordNameStrategy`, or `TopicRecordNameStrategy`. Default: `TopicNameStrategy`.
- `spec.connectClusters`: Kafka Connect clusters of the namespace. Must be declared in the Ns4Kafka configuration.
- `spec.topicValidator`: Constraints for topics.
- `spec.connectValidator`: Constraints for connectors.
- `spec.tableflowTopicValidator`: Constraints for Tableflow topics.

##### Topic Validation Constraints

Topic validation constraints define a list of topic properties that must adhere to rules specified by the `validation-type`.
They apply to all topics using `spec.topicValidator.validationConstraints`. 

```yml
topicValidator:
  validationConstraints:
    <property>:
      validation-type: <validation-type>
```

The `property` field can be any topic configuration property, or:

- `name`: Topic name.
- `partitions`: Number of partitions.
- `replication.factor`: Replication factor.

##### Connector Validation Constraints

Connector validation constraints define a list of connector properties that must adhere to rules specified by the `validation-type`.
They are applied using one of the following:

- `spec.connectValidator.validationConstraints`: Constraints applied to all connectors.
- `spec.connectValidator.sourceValidationConstraints`: Constraints applied to source connectors.
- `spec.connectValidator.sinkValidationConstraints`: Constraints applied to sink connectors.
- `spec.connectValidator.classValidationConstraints`: Constraints applied to connectors of a specific class.

```yml
connectValidator:
  validationConstraints:
    <property>:
      validation-type: <validation-type>
  sourceValidationConstraints:
    <property>:
      validation-type: <validation-type>
  sinkValidationConstraints:
    <property>:
      validation-type: <validation-type>
  classValidationConstraints:
    <connector-class>:
      <property>:
        validation-type: <validation-type>
```

The `property` field can be any connector configuration property, or:

- `name`: Connector name.

The `connector-class` field can be any valid connector class, such as `io.confluent.connect.jdbc.JdbcSinkConnector`.

##### Tableflow Topic Validation Constraints

Tableflow topic validation constraints define a list of Tableflow topic properties that must adhere to rules specified by the `validation-type`.
They apply to all Tableflow topics using `spec.tableflowTopicValidator.validationConstraints`.

```yml
tableflowTopicValidator:
  validationConstraints:
    <property>:
      validation-type: <validation-type>
```

The `property` field can be:

- `name`: Tableflow topic name.
- `tableFormats`: Table formats.
- `storage.kind`: Storage kind.
- `retentionMs`: Snapshot retention in milliseconds.
- `errorHandlingMode`: Error handling mode.

##### Validation Constraint Types

Multiple types of validation constraints are supported.

###### Range

Ensures that the property falls within the specified range, defined by optional `min` and `max` limits.

```yml
topicValidator:
  validationConstraints:
    partitions:
      validation-type: Range
      optional: false
      min: 1
      max: 6
```

The parameters of the `Range` validation type are:
- `min` (optional): Minimum allowed value for the property.
- `max` (optional): Maximum allowed value for the property.
- `optional` (default: `false`): Whether the property can be omitted without causing a validation error.

###### ValidList

Ensures that the property is a comma-separated list of strings, where each string must be part of the predefined
`validStrings` list.

```yml
topicValidator:
  validationConstraints:
    cleanup.policy:
      validation-type: ValidList
      validStrings:
        - delete
        - compact
```

The parameters of the `ValidList` validation type are:
- `validStrings`: List of valid strings that each item in the comma-separated list must match.
- `optional` (default: `false`): Whether the property can be omitted without causing a validation error.

###### ValidString

Ensures that the property is a string that matches one of the values specified in the `validStrings` list.

```yml
connectValidator:
  validationConstraints:
    connector.class:
      validation-type: ValidString
      optional: false
      validStrings:
        - io.confluent.connect.jdbc.JdbcSinkConnector
        - io.confluent.connect.jdbc.JdbcSourceConnector
```

The parameters of the `ValidString` validation type are:
- `validStrings`: List of valid strings that the property must match.
- `optional` (default: `false`): Whether the property can be omitted without causing a validation error.

###### NonEmptyString

Ensures that the property is a non-empty string.

```yml
connectValidator:
  validationConstraints:
    key.converter:
      validation-type: NonEmptyString
```

###### ContainsList

Ensures that the property is a comma-separated list of strings that contains all the items defined in the `mandatoryStrings` list.

```yml
connectValidator:
  validationConstraints:
    topic.blacklist:
      validation-type: ContainsList
      mandatoryStrings:
        - ns1.topic1
        - ns1.topic2
```

The parameters of the `ContainsList` validation type are:
- `mandatoryStrings`: List of strings that must be included in the comma-separated list.

###### RegexPattern

Ensures that the property matches a specified regular expression pattern.

```yml
topicValidator:
  validationConstraints:
    name:
      validation-type: RegexPattern
      regex: "^[a-zA-Z0-9._-]+$"
      strict: false
```

The parameters of the `RegexPattern` validation type are:
- `regex`: Regular expression that the property must match.
- `strict` (default: `false`): Whether to apply the regular expression strictly. If `true`, a mismatch fails the validation. If `false`, the validation passes with a warning.

###### CompositeValidator

Ensures that the property satisfies multiple validation rules. The property is valid only if it meets all specified
validators.

```yml
connectValidator:
  validationConstraints:
    connector.class:
      validation-type: CompositeValidator
      validators:
        - validation-type: NonEmptyString
        - validation-type: ValidString
          validStrings:
            - io.confluent.connect.jdbc.JdbcSinkConnector
            - io.confluent.connect.jdbc.JdbcSourceConnector
```

The parameters of the `CompositeValidator` validation type are:
- `validators`: List of validation rules that the property must satisfy.

#### ACL Owner-typed

The `AccessControlEntry` with owner permissions define the resources a namespace owns.

An owner-typed ACL is identified by its name and associated namespace.
A namespace can have _n_ owner-typed ACLs.
Two owner-typed ACLs with different names that cover the same resources cannot be created in the same namespace. They can only exist in different namespaces.

```yml
---
apiVersion: v1
kind: AccessControlEntry
metadata:
  name: acl-topic-myNamespace
  namespace: myNamespace
spec:
  resourceType: TOPIC
  resource: myPrefix.
  resourcePatternType: PREFIXED
  permission: OWNER
  grantedTo: myNamespace
```

- `spec.resourceType`: Resource type to own. Can be `TOPIC`, `GROUP`, `CONNECT`, or `CONNECT_CLUSTER`.
- Using this ACL, the namespace `myNamespace` will be the owner of topics prefixed by `myPrefix.`. No one else is able to
  modify these resources.

#### Role Binding

The `RoleBinding` resource links a namespace to a project team.

A role binding is identified by its name and associated namespace.
A namespace can have _n_ role bindings.

```yaml
---
apiVersion: v1
kind: RoleBinding
metadata:
  name: rb-myNamespace
  namespace: myNamespace
spec:
  role:
    resourceTypes:
      - schemas
      - schemas/config
      - topics
      - topics/import
      - topics/delete-records
      - connectors
      - connectors/import
      - connectors/change-state
      - connect-clusters
      - connect-clusters/vaults
      - acls
      - api-keys
      - consumer-groups
      - consumer-groups/reset
      - streams
    verbs:
      - GET
      - POST
      - PUT
      - DELETE
  subject:
    subjectType: GROUP
    subjectName: myGitLabGroup
---
apiVersion: v1
kind: RoleBinding
metadata:
  name: rb2-myNamespace
  namespace: myNamespace
spec:
  role:
    resourceTypes:
      - quota
    verbs:
      - GET
  subject:
    subjectType: GROUP
    subjectName: myGitLabGroup
```

- `spec.role.resourceTypes`: Resource types the role gives access to.
- `spec.role.verbs`: HTTP verbs allowed on these resource types. Can be `GET`, `POST`, `PUT`, or `DELETE`.
- `spec.subject.subjectType`: Type of subject. Can be `GROUP` or `USER`.
- `spec.subject.subjectName`: Name of the subject.
- Using this role binding, members of the group `myGitLabGroup` can access the namespace `myNamespace` and are granted permissions to the related Ns4Kafka endpoints.

#### Quota

The `ResourceQuota` limits the use of resources.

A quota is identified by its associated namespace only.
A namespace can have only one quota.

```yml
apiVersion: v1
kind: ResourceQuota
metadata:
  name: quota-myNamespace
  namespace: myNamespace
spec:
  count/topics: 10
  count/partitions: 60
  count/connectors: 5
  count/api-keys: 5
  disk/topics: 500MiB
  user/consumer_byte_rate: 204800
  user/producer_byte_rate: 204800
```

- `spec.count/topics`: Maximum number of deployable topics.
- `spec.count/partitions`: Maximum number of deployable partitions.
- `spec.count/connectors`: Maximum number of deployable connectors.
- `spec.count/api-keys`: Maximum number of Confluent Cloud API keys. Confluent Cloud only.
- `spec.disk/topics`: Maximum size of all topics. Computed from the sum of _retention.bytes_ * _number of
  partitions_ of all topics. Accepted units are byte (B), kibibyte (KiB), mebibyte (MiB), and gibibyte (GiB).
- `spec.user/consumer_byte_rate`: Consumer network bandwidth quota before throttling, in bytes/sec.
- `spec.user/producer_byte_rate`: Producer network bandwidth quota before throttling, in bytes/sec.

## CI/CD

Kafkactl can be easily integrated into a CI/CD pipeline using
the [Docker images](https://hub.docker.com/repository/docker/michelin/kafkactl) available on Docker Hub.

Here are two examples of how you can use the Kafkactl Docker images in your pipeline, one for
the `kafkactl:<version>-native` image and one for the kafkactl:<version> image:

```yaml
kafkactl:
  stage: kafkactl
  image:
    name: michelin/kafkactl:<version>-native
    entrypoint: [ '/bin/sh', '-c' ]
  before_script:
    - export KAFKACTL_CURRENT_NAMESPACE=test
    - export KAFKACTL_API=https://ns4kafka-dev-api.domain.com
    - export KAFKACTL_USER_TOKEN=${GITLAB_TOKEN}
  script:
    - kafkactl get all
```

```yaml
kafkactl:
  stage: kafkactl
  image:
    name: michelin/kafkactl:<version>
    entrypoint: [ '/bin/sh', '-c' ]
  before_script:
    - export KAFKACTL_CURRENT_NAMESPACE=test
    - export KAFKACTL_API=https://ns4kafka-dev-api.domain.com
    - export KAFKACTL_USER_TOKEN=${GITLAB_TOKEN}
  script:
    - java -jar /home/app/application.jar get all
```

- `KAFKACTL_CURRENT_NAMESPACE` specifies the namespace to use.
- `KAFKACTL_API` is the URL of Ns4Kafka in which to deploy.
- `KAFKACTL_USER_TOKEN` contains the GitLab token.

## Contribution

We welcome contributions from the community! Before you get started, please take a look at
our [contribution guide](https://github.com/michelin/kafkactl/blob/main/CONTRIBUTING.md) to learn about our guidelines
and best practices. We appreciate your help in making Kafkactl a better tool for everyone.
