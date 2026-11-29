#
# Copyright (C) 2026 Philip Helger (www.helger.com)
# philip[at]helger[dot]com
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#         http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

# Dockerfile for phorm-uploader
# Uses the executable JAR that was built with "mvn clean install" (target/phorm-uploader-*.jar).
#   docker build -t phorm-uploader .

FROM eclipse-temurin:21-alpine

LABEL maintainer="Philip Helger <philip@helger.com>"
LABEL org.opencontainers.image.title="phorm-uploader"
LABEL org.opencontainers.image.description="Web application to upload and manage artefacts in phorm repositories"
LABEL org.opencontainers.image.url="https://github.com/phax/phorm-uploader"

# The directory is group owned by GID 0 with the group permissions mirroring the owner permissions,
# so the image also runs as an arbitrary non-root UID (Kubernetes "restricted" PodSecurity profile,
# OpenShift). This must happen before the VOLUME instruction, because changes to a volume path made
# after its VOLUME line are discarded.
RUN mkdir -p /var/phorm-uploader/data && \
    chgrp -R 0 /var/phorm-uploader/data && \
    chmod -R g=u /var/phorm-uploader/data

VOLUME /tmp
VOLUME /var/phorm-uploader/data

# Store all ph-oton data (users, roles, audit, ...) below the data volume declared above
ENV GLOBAL_DATAPATH=/var/phorm-uploader/data/

COPY --chmod=0444 target/phorm-uploader-*-SNAPSHOT.jar /app.jar

EXPOSE 8080

# Liveness: "/ping" only tells that the process answers. The readiness ("/ready") must not be used here:
# a container that is merely not ready (e.g. broken repository configuration) must not be restarted in a loop.
# The alpine image provides wget via BusyBox. The port is the default of the application.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -q -O /dev/null http://localhost:8080/ping || exit 1

# Disable the HotSpot Base64 intrinsic as mitigation for CVE-2026-114938 ("Java2Shell")
ENTRYPOINT ["java", \
            "-XX:-UseBASE64Intrinsics", \
            "-Djava.security.egd=file:/dev/urandom", \
            "-XX:InitialRAMPercentage=10", \
            "-XX:MinRAMPercentage=50", \
            "-XX:MaxRAMPercentage=80", \
            "-jar", "/app.jar"]
