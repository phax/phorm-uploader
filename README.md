# phorm-uploader

Web UI to upload and manage artefacts in custom [phorm](https://github.com/phax/phorm) rule repositories (ph-diver based).
It provides the functionality of the [ph-scuba](https://github.com/phax/ph-scuba) command line client behind a login.

Planned stack: Spring Boot, Java 21+, ph-oton with ph-oton-bootstrap5, ph-scuba, ph-diver.

Status: early development (project skeleton with login, no upload functionality yet). Design, decisions and plan are in the [wiki](https://github.com/phax/phorm-uploader/wiki).

# News and noteworthy

v0.1.0 - work in progress
* Initial planning: architecture, decision records and implementation plan documented in the wiki.
* Added the project skeleton: Spring Boot with the ph-oton UI, login with the roles `viewer`, `uploader` and `admin`, and a Dockerfile.
