java -jar ./judo-rdbms-schema-cli/target/judo-perisstence-rdbms-schema-cli-1.0.0-SNAPSHOT.jar \
--dbName judo \
--dbType postgresql \
--modelName TestUpdateAction \
--baseVersion 1.0.0 \
--updateVersion 1.0.1-516266452b093fc6e8a02312f7fe897f2dc99865 \
--dbHost localhost \
--dbPort 5432 \
--dbName judo \
--dbUser judo \
--dbPassword judo \
--directory /Project/judo-ng/runtime/judo-rdbms-schema/judo-rdbms-schema-cli/src/test/resources/


java -jar ./judo-rdbms-schema-cli/target/judo-perisstence-rdbms-schema-cli-1.0.0-SNAPSHOT.jar \
generate \
--modelName TestUpdateAction \
--baseModelFile /Project/judo-ng/runtime/judo-rdbms-schema/judo-rdbms-schema-cli/src/test/resources/1_0_0_to_1_0_1-eaac34784fdb39e0ea9a84d0d317a80a0094c877/TestUpdateAction-rdbms_1.0.0_hsqldb.model \
--updateModelFile /Project/judo-ng/runtime/judo-rdbms-schema/judo-rdbms-schema-cli/src/test/resources/1_0_0_to_1_0_1-eaac34784fdb39e0ea9a84d0d317a80a0094c877/TestUpdateAction-rdbms_1.0.1-eaac34784fdb39e0ea9a84d0d317a80a0094c877_hsqldb.model \
--dbType hsqldb \
--outputDirectory /Project/judo-ng/runtime/judo-rdbms-schema/judo-rdbms-schema-cli/target/test/ \
--reviewScriptDirectory /Project/judo-ng/runtime/judo-rdbms-schema/judo-rdbms-schema-cli/src/test/resources/1_0_0_to_1_0_1-eaac34784fdb39e0ea9a84d0d317a80a0094c877/
