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
* Added the pages "Upload" (role `uploader`) and "Validate" (all users): files are checked by their extension with the ph-scuba content checks, optionally against an expected SHA-256 hash value, and uploaded to a writable repository or only checked ("Check only").
  The archive is write-once: nothing is ever deleted and an existing artefact can only be overwritten if its version is a SNAPSHOT version.
  Writes to one repository are serialised, a reload of the repository configuration waits for running writes, and every upload attempt is audited.
  The maximum file size is configured with `phorm.uploader.upload.max-size` (default 10 MB).
* Added the page "VES status" with everything about the status of a VES of the selected repository: the current status with its history, `ves add-status`, `ves deprecate`, `ves undeprecate` (revert a deprecation), `ves validity` and the resolution of `latest`, `latest-release` and `latest-active`.
  Reading is possible for every user; changes need the role `uploader`, a writable repository and an explicit confirmation, are recorded with the logged in user in the history of the status and are audited.
  The status of built-in VES of phorm is never changed.
  Files with the file extensions `.ves` and `.status` cannot be uploaded with the page "Upload".
* Updated ph-scuba to 1.2.0.
* Added the wizard "Publish XSD" (role `uploader`): upload an XML Schema (`.xsd`) or a ZIP with an XML Schema and everything it includes or imports, and the VES is generated and uploaded after the file.
  A check shows what would be written, with a complete dry run of the VES checks of ph-scuba and the loader of phive, the SHA-256 of every artefact and the version suggestion (next major, minor and micro); nothing is written before "Publish".
  The resource is written first and the VES last, always with the WORM policy, content checks, write lock and audit of the upload.
  An artefact that already exists with identical content counts as done, so an interrupted run can be repeated with the same input.
  The form can be prefilled from an existing VES of the repository.
  References of the XML Schemas in a ZIP must be resolvable inside the ZIP.
  The limits of a ZIP are configured with `phorm.uploader.upload.zip.max-unzipped-size` (default 50 MB) and `phorm.uploader.upload.zip.max-entry-count` (default 10000), as in phive.
* Added the wizard "Publish Schematron / XSLT" (role `uploader`): upload a Schematron (`.sch`), a ZIP with a Schematron and the files it includes, or a single XSLT (`.xslt`, `.xsl`), and the VES is generated and uploaded after the file.
  Modes: the Schematron as is (resource type `sch` with the engine ISO Schematron, SchXslt or SchXslt2 in the VES, default SchXslt2), the Schematron transpiled to an XSLT in memory before the upload (same three transpilers; only the XSLT is uploaded, as resource type `xslt` without an engine), or an XSLT as is.
  The check, the publishing order, the WORM policy, the version suggestion and the form prefill are the same as for "Publish XSD".
  The includes and abstract patterns of a ZIP are resolved in memory (`SchematronZipResolver` of phive), so the stored Schematron or XSLT is not identical to the main file of the ZIP; the SHA-256 of the uploaded file, the mode, the engine and the version of ph-schematron are part of the audit record.
  An XSLT must be a single file without `xsl:include` and `xsl:import`; a single `.sch` must not include other files.
  The names inside an XSLT transpiled with SchXslt or SchXslt2 differ from run to run; a repeated run with the same input, engine and ph-schematron version keeps the XSLT that is already in the repository.
* Updated ph-schematron to 11.1.0-SNAPSHOT (for the in-memory conversion of a Schematron to an XSLT).
