# phorm-uploader

Web UI to upload and manage artefacts in custom [phorm](https://github.com/phax/phorm) rule repositories (ph-diver based).
It provides the functionality of the [ph-scuba](https://github.com/phax/ph-scuba) command line client behind a login.

Planned stack: Spring Boot, Java 21+, ph-oton with ph-oton-bootstrap5, ph-scuba, ph-diver.

Status: early development, not yet released. Uses the released phorm-client 2.0.0. Implemented: login and administration, repository registry and browser, validate and upload with the WORM policy, VES status page, wizards for XSD and Schematron / XSLT, phorm integration, health and readiness checks. Usage, configuration and operations are described in the [wiki](https://github.com/phax/phorm-uploader/wiki), together with design, decisions and plan.

# News and noteworthy

v0.1.0 - work in progress
* Requires at least ph-commons 12.9.2
* Initial version
* Added the class `CPhormUploaderVersion` with the constants `BUILD_VERSION` and `BUILD_TIMESTAMP`, read from the build-time generated `phorm-uploader-version.properties`
* Added the Docker build script `docker/build-all.sh [version]` (image `phelger/phorm-uploader`, linux/amd64 and linux/arm64)
* Updated to ph-scuba 2.0.0, phorm-client 2.0.0, ph-schematron 11.2.0 and ph-commons 12.9.2
* The Schematron wizard selects Saxon explicitly as the Schematron XSLT processor, as phive now also brings phoxtrot onto the class path
* An uploaded `.status` file only replaces an existing status if its history starts with the unchanged existing history; refusals of ph-scuba (e.g. modified history, validity dates out of order) are reported as "Refused" with a reason instead of "Nothing changed"
