# The plugin archive holds binaries for every CPU type, so this stage runs natively and
# nothing needs emulating when building for the compute box.
FROM --platform=$BUILDPLATFORM alpine:3.22 AS plugin
ADD --checksum=sha256:df4348621321aa69f146c7d9583b740338eaef24a55f4fac9f9d1de03ee81cc8 \
    https://github.com/VictoriaMetrics/victorialogs-datasource/releases/download/v0.36.1/victoriametrics-logs-datasource-v0.36.1.tar.gz \
    /tmp/plugin.tar.gz
RUN mkdir /plugins && tar -xzf /tmp/plugin.tar.gz -C /plugins

FROM grafana/grafana:13.4.0
# Outside /var/lib/grafana, which is a data volume and would hide plugin upgrades.
COPY --from=plugin /plugins /var/lib/grafana-plugins
ENV GF_PATHS_PLUGINS=/var/lib/grafana-plugins
