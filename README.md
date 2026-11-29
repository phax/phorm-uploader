# phorm-uploader

Web UI to upload and manage artefacts in custom [phorm](https://github.com/phax/phorm) rule repositories (ph-diver based).
It provides the functionality of the [ph-scuba](https://github.com/phax/ph-scuba) command line client behind a login.

Planned stack: Spring Boot, Java 21+, ph-oton with ph-oton-bootstrap5, ph-scuba, ph-diver.

Status: early development (project skeleton with login, no upload functionality yet). Design, decisions and plan are in the [wiki](https://github.com/phax/phorm-uploader/wiki).

# News and noteworthy

v0.1.0 - work in progress
* Initial planning: architecture, decision records and implementation plan documented in the wiki.
* Added the project skeleton: Spring Boot with the ph-oton UI, login with the roles `viewer`, `uploader` and `admin`, and a Dockerfile.
* Added the default ph-oton administration pages (security, monitoring, system information, application information, data, utilities, settings) for the `admin` role, and a change password page for every user.
* The initial password of the predefined administrator can be configured with `phorm.uploader.admin.initial-password`.
  If it is not configured, the default password is used, a warning is logged and a notice is shown on the start page until the password was changed.
* Added the repository registry: the ph-diver repository configuration file (`phorm.uploader.repository.config`, types `localfs`, `http` and `aws-s3`) is read on startup and on demand, and the new page "Repositories" shows the state of every repository.
* Added the page "Browse": groups and artifacts (if the repository has a top-level table of contents), the versions of an artefact with SNAPSHOT/release marking, and the lookup of an artefact with its existence and stored SHA-256, like `scuba versions` and `scuba exists`.
* Added an optional "Probe" for repositories whose readability is "Not verified" (`http`, `aws-s3`); the time limit is configured with `phorm.uploader.repository.probe-timeout-ms`.
