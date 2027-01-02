# Robot telemetry

An OpenTelemetry Collector, VictoriaLogs (logs), Prometheus (metrics) and Grafana. The robot code sends to the
collector; you look at Grafana. It is optional: the robot and simulator run fine without it.

Requires a SeriouslyCommonLib release with telemetry support.

## On your laptop, with the simulator

```
cd observability
docker compose up -d
```

Open <http://localhost:3000> and run the simulator. Stop the stack with `docker compose down`. Data is kept until
you add `-v`.

## On the robot's compute box

The box is one of the robot's Orange Pi 5s, set up with
[photon-image-modifier](https://github.com/Team488/photon-image-modifier). That image already has Docker, SSH and
the `pi` login, so it needs no internet. To check it, run on the box:

```
docker compose version
```

If that fails, install `docker-compose-plugin` while the box has internet. Then set `observabilityHost` in
`gradle.properties` to that Pi's address or `.local` name, and set the `OtelEndpoint` robot Preference to
`<that address>:4318`.

Then, from the project root:

| When | Command | Needs |
|---|---|---|
| Image versions change | `./gradlew fetchObservabilityImages` | internet |
| After fetching | `./gradlew deployObservabilityImages` | connection to the box |
| Configs or dashboards change | `./gradlew deployObservability` | connection to the box |

Only images and files that differ from what is on the box are copied. A changed image is copied whole.

The box's `observabilityHost`, `observabilityPort`, `observabilityUser`, `observabilityPassword`,
`observabilityPlatform` and `observabilityCpus` are set in `gradle.properties`. Override one for a single run with
`-Pname=value`.

The password is checked into git on purpose. It is the Orange Pi image's default.

## Dashboards

The files in `grafana/dashboards/` are the source of truth. To change one, edit it in Grafana, save it, then run
`./gradlew exportDashboards` and commit the result. Keep new dashboards in the **Robot** folder or they are not
exported. Unexported edits are overwritten when the file next changes. To export from the box, add
`-PgrafanaUrl=http://otel.local:3000`.

## Before you rely on it

- Anyone on the same network can view and edit dashboards without logging in, and Grafana still has its default
  `admin` / `admin` account. Change that password on the box.
- Viewing Grafana over the field radio may require a port the field allows. Check the current game manual.
- The box needs a correct clock, or recent data can be missing from dashboards.
- Logs and metrics are kept for 30 days.
