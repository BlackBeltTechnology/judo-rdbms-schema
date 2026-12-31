## Tasks for judo-rdbms-schema

Part of feature: **karaf45-jakarta-runtime**

# judo-rdbms-schema (rank 8)

Change `karaf45-jakarta-runtime`. Build and test on JDK 21.

The script is enough here; the module passed its tests with it (design D9). Keep the other `javax` packages.

- [x] Run `python openspec/changes/karaf45-jakarta-runtime/convert-jakarta.py <module>` from the superproject, in a commit of its own (design D2, D3)
- [x] The module build passes, with the command from the agent prompt
- [x] Bind the HSQLDB server of `RdbmsDatasourceFixture` to loopback: with a wildcard bind it could share a port with another local process, and the build failed at random
