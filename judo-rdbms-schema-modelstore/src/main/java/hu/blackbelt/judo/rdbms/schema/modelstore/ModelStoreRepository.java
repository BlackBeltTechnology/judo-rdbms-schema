package hu.blackbelt.judo.rdbms.schema.modelstore;

import com.vdurmont.semver4j.Semver;
import org.osgi.framework.Version;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.lob.DefaultLobHandler;

import javax.sql.DataSource;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static hu.blackbelt.judo.rdbms.schema.modelstore.ModelStoreDaoHelper.*;

public class ModelStoreRepository {

    private final JdbcTemplate jdbcTemplate;
    private final DefaultLobHandler lobHandler = new DefaultLobHandler();
    private final String table;

    public ModelStoreRepository(DataSource dataSource, String table) {
        this.table = table;
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    public Optional<Version> getLatestVersion(String modelName) {
        return getLatestVersionByType(modelName, null);
    }

    public Optional<Version> getLatestVersionByType(String modelName, String type) {
        List<Version> allVersions =
                type == null ?
                        jdbcTemplate.query(allVersions(table, modelName), versionRowMapper()) :
                        jdbcTemplate.query(allVersionsForType(table, modelName, type), versionRowMapper());

        Collections.sort(allVersions);
        Version latestVersion = null;
        if (allVersions.size() > 0) {
            latestVersion = allVersions.get(allVersions.size() - 1);
        }
        return Optional.ofNullable(latestVersion);
    }

    public Optional<ModelVersion> getLatestModelVersion(String modelName) {
        return getLatestModelVersionByType(modelName, null);
    }

    public Optional<ModelVersion> getLatestModelVersionByType(String modelName, String type) {
        /*
        Semver latestVersion = jdbcTemplate.queryForObject(
                latestVersionStatement(table, modelName),
                versionRowMapper());
         */

        List<Version> allVersions =
                type == null ?
                        jdbcTemplate.query(allVersions(table, modelName), versionRowMapper()) :
                        jdbcTemplate.query(allVersionsForType(table, modelName, type), versionRowMapper());

        Collections.sort(allVersions);
        Version latestVersion = null;
        if (allVersions.size() > 0) {
            latestVersion = allVersions.get(allVersions.size() - 1);
        }
        if (latestVersion == null) {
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
                    insertPreparedStatementCallback(modelVersion, entry, lobHandler));
        }
        return readVersion(modelVersion.getModelName(), modelVersion.getVersion());
    }

    public final ModelVersion addEntryToVersion(String modelName, Version version, ModelVersion.ModelEntry entry) {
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

    public ModelVersion readVersion(String modelName, Version modelVersion) {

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
