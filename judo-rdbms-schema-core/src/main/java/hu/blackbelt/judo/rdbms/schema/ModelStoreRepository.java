package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.rdbms.schema.helper.ModelStoreDaoHelper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.lob.DefaultLobHandler;

import javax.sql.DataSource;

import java.util.Optional;

import static hu.blackbelt.judo.rdbms.schema.helper.ModelStoreDaoHelper.*;

public class ModelStoreRepository {

    private final JdbcTemplate jdbcTemplate;
    private final DefaultLobHandler lobHandler = new DefaultLobHandler();
    private final String table;

    public ModelStoreRepository(DataSource dataSource, String table) {
        this.table = table;
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    public Optional<ModelVersion> getLatestVersion(String modelName) {
        String latestVersion = jdbcTemplate.queryForObject(
                latestVersionStatement(table, modelName),
                latestVersionRowMapper());
        if (latestVersion == null || latestVersion.trim().equals("")) {
            return Optional.empty();
        } else {
            return Optional.of(readVersion(modelName, latestVersion));
        }
    }

    public final ModelVersion addVersion(ModelVersion modelVersion) {
        boolean versionExists = jdbcTemplate.queryForObject(
                checkVersionExistsStatement(table, modelVersion.getModelName(), modelVersion.getVersion()),
                    checkVersionExistsRowMapper());

        if (versionExists) {
            throw new IllegalStateException("Version " + modelVersion + " already exists");
        }

        for (ModelVersion.ModelEntry entry : modelVersion.getEntries()) {
            jdbcTemplate.execute(insertStatement(table),
                    insertPreparedStatementCallback(modelVersion, entry, lobHandler)
);
        }
        return readVersion(modelVersion.getModelName(), modelVersion.getVersion());
    }

    public final ModelVersion addEntryToVersion(String modelName, String version, ModelVersion.ModelEntry entry) {
        boolean versionExists = jdbcTemplate.queryForObject(
                checkVersionExistsStatement(table, modelName, version),
                checkVersionExistsRowMapper());

        if (!versionExists) {
            throw new IllegalStateException("Version " + version + " does not exists for model " + modelName);
        }
        ModelVersion modelVersion = readVersion(modelName, version);
        if (!modelVersion.getEntries().stream().filter(e -> e.getModelType().equals(entry.getModelType())).findFirst().isPresent()) {
            jdbcTemplate.execute(ModelStoreDaoHelper.insertStatement(table),
                    insertPreparedStatementCallback(modelVersion, entry, lobHandler));
            modelVersion = readVersion(modelName, version);
        }
        return modelVersion;
    }

    public ModelVersion readVersion(String modelName, String modelVersion) {

        boolean versionExists = jdbcTemplate.queryForObject(
                checkVersionExistsStatement(table, modelName, modelVersion),
                checkVersionExistsRowMapper());

        if (!versionExists) {
            throw new IllegalStateException("Version " + modelVersion + " does not exists for model " + modelName);
        }

        ModelVersion.ModelVersionBuilder modelVersionBuilder = ModelVersion.buildVersion();

        jdbcTemplate.query(readVersionStatement(table, modelName, modelVersion),
                readVersionRowMapper(modelVersionBuilder, lobHandler));

        return modelVersionBuilder.build();
    }
}
