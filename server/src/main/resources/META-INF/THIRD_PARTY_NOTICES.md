# Published public artifact compatibility research

This independent Java adapter uses standard OpenTelemetry OTLP/HTTP JSON metric shape. The optional `highlight.project_id` resource attribute was identified in these publicly distributed Apache-2.0 npm packages (no organization repositories or private sources were accessed):

- `@launchdarkly/observability` 1.6.4, integrity `sha512-PnGrtBNSVI1cL2pfus8lWIgLvWQaP4wyfb4mDPA1jz8wn+gvmntaDvblpDpqfxeCZupVh5V6Y1GkLFf9iNf9nw==`.
- `@launchdarkly/o11y` 1.12.0, integrity `sha512-6I/1bMTJclPYlXwH4vmPnF5p6U+/fZvTvOGJZDYYdwS9lT4Ru5180AvtIvpvC+dwmPVx3psTngEbSLxKlq2Hcg==`.

Upstream copyright: Copyright 2025 Catamorphic, Co. License: Apache License, Version 2.0. The exact published copyright/license notice is preserved in `UPSTREAM-LICENSE.txt`. No upstream executable code is bundled; Java collection, privacy constraints, batching, transport and JSON encoding were implemented independently. The published browser adapter's `telemetry.distro.name` is not used or impersonated. No browser user agent, language, persistent session ID, interactions, replay or user context are collected.

## Dedicated server artifact

Official published Maven Central packages below declare Apache License 2.0 in their exact POMs. The exact upstream JAR bytes are nested intact (except the two runtime-telemetry Java8/17 packages combined into a single collision-free module; package classes/services/notices retained). Original notices inside official SDK JAR are preserved. See sdk-lock.json for SHA256. No server SDK classes are bundled into the client artifact. The stock Collector is an optional external deployment component, not bundled.

- `com.launchdarkly:launchdarkly-java-server-sdk:7.17.3` — Apache-2.0.
- `com.launchdarkly:launchdarkly-java-server-sdk-observability:0.2.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-api:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-api-incubator:1.51.0-alpha` — Apache-2.0.
- `io.opentelemetry:opentelemetry-context:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-exporter-common:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-exporter-otlp:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-exporter-otlp-common:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-exporter-sender-jdk:1.51.0` — Apache-2.0.
- `io.opentelemetry.instrumentation:opentelemetry-instrumentation-api:2.17.0` — Apache-2.0.
- `io.opentelemetry.instrumentation:opentelemetry-instrumentation-api-incubator:2.17.0-alpha` — Apache-2.0.
- `io.opentelemetry.instrumentation:opentelemetry-log4j-appender-2.17:2.17.0-alpha` — Apache-2.0.
- `io.opentelemetry.instrumentation:opentelemetry-log4j-context-data-2.17-autoconfigure:2.17.0-alpha` — Apache-2.0.
- `io.opentelemetry.instrumentation:opentelemetry-runtime-telemetry-java17:2.17.0-alpha` — Apache-2.0.
- `io.opentelemetry.instrumentation:opentelemetry-runtime-telemetry-java8:2.17.0-alpha` — Apache-2.0.
- `io.opentelemetry:opentelemetry-sdk:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-sdk-common:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-sdk-extension-autoconfigure-spi:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-sdk-logs:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-sdk-metrics:1.51.0` — Apache-2.0.
- `io.opentelemetry:opentelemetry-sdk-trace:1.51.0` — Apache-2.0.
- `io.opentelemetry.semconv:opentelemetry-semconv:1.34.0` — Apache-2.0.

## License text

The complete Apache License 2.0 is in LICENSE and embedded as META-INF/LICENSE.txt in both artifacts. The original upstream copyright notices are preserved separately.
