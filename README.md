# phorm-uploader

Web UI to upload and manage artefacts in custom [phorm](https://github.com/phax/phorm) rule repositories (ph-diver based).
It provides the functionality of the [ph-scuba](https://github.com/phax/ph-scuba) command line client behind a login.

Planned stack: Spring Boot, Java 21+, ph-oton with ph-oton-bootstrap5, ph-scuba, ph-diver.

Status: early development, not yet released. Uses the released phorm-client 1.1.0 (for phorm 3.0.0). Implemented: login and administration, repository registry and browser, validate and upload with the WORM policy, VES status page, wizards for XSD and Schematron / XSLT, phorm integration, health and readiness checks. Usage, configuration and operations are described in the [wiki](https://github.com/phax/phorm-uploader/wiki), together with design, decisions and plan.

# News and noteworthy

v0.1.0 - work in progress
* Initial version
* Added the Docker build script `docker/build-all.sh [version]` (image `phelger/phorm-uploader`, linux/amd64 and linux/arm64)
