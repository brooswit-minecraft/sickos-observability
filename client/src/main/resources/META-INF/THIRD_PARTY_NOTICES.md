# Published public artifact compatibility research

This independent Java adapter uses standard OpenTelemetry OTLP/HTTP JSON metric shape. The optional `highlight.project_id` resource attribute was identified in these publicly distributed Apache-2.0 npm packages (no organization repositories or private sources were accessed):

- `@launchdarkly/observability` 1.6.4, integrity `sha512-PnGrtBNSVI1cL2pfus8lWIgLvWQaP4wyfb4mDPA1jz8wn+gvmntaDvblpDpqfxeCZupVh5V6Y1GkLFf9iNf9nw==`.
- `@launchdarkly/o11y` 1.12.0, integrity `sha512-6I/1bMTJclPYlXwH4vmPnF5p6U+/fZvTvOGJZDYYdwS9lT4Ru5180AvtIvpvC+dwmPVx3psTngEbSLxKlq2Hcg==`.

Upstream copyright: Copyright 2025 Catamorphic, Co. License: Apache License, Version 2.0. The exact published copyright/license notice is preserved in `UPSTREAM-LICENSE.txt`. No upstream executable code is bundled; Java collection, privacy constraints, batching, transport and JSON encoding were implemented independently. The published browser adapter's `telemetry.distro.name` is not used or impersonated. No browser user agent, language, persistent session ID, interactions, replay or user context are collected.

The complete Apache License 2.0 is also embedded as META-INF/LICENSE.txt.
