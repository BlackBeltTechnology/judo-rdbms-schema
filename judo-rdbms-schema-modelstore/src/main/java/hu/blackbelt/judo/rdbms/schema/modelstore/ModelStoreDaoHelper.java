package hu.blackbelt.judo.rdbms.schema.modelstore;

import org.osgi.framework.Version;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.lob.LobHandler;

import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;
import static org.osgi.framework.Version.parseVersion;

public final class ModelStoreDaoHelper {
    public static final String NAME = "NAME";
    public static final String TYPE = "TYPE";
    public static final String VERSION = "VERSION";
    public static final String DATA = "DATA";
    public static final String SIZE = "SIZE";
    public static final String CREATE_TIME = "CREATE_TIME";

    public static String checkVersionExistsStatement(String tableName, String name, Version version) {
        return "SELECT count(*) FROM " + tableName + " WHERE " + NAME + " = '" + name + "' AND " + VERSION + " = '" + version +"';";
    }
    public static RowMapper<Boolean> checkVersionExistsRowMapper() {
        return (rs, rowNum) -> rs.getInt(1) > 0;
    }

    public static String latestVersionStatement(String tableName, String name) {
        return "SELECT max(" + VERSION + ") FROM " + tableName + " WHERE " + NAME + "='" + name + "';";
    }

    public static String allVersions(String tableName, String name) {
        return "SELECT DISTINCT " + VERSION + " FROM " + tableName + " WHERE " + NAME + "='" + name + "';";
    }

    public static String allVersionsForType(String tableName, String name, String type) {
        return "SELECT DISTINCT " + VERSION + " FROM " + tableName + " WHERE " + NAME + "='" + name + "' AND " + TYPE + "='" + type + "';";
    }

    public static RowMapper<Version> versionRowMapper() {
        return (rs, rowNum) -> createVersion(rs.getString(1));
    }

    public static String insertStatement(String tableName) {
        return "INSERT INTO " + tableName +
                " (" + NAME + "," + TYPE + "," + VERSION + "," + SIZE + "," + CREATE_TIME + "," + DATA + ")"
            + "VALUES(?, ?, ?, ?, ?, ?);";}

    public static PreparedStatementCallback insertPreparedStatementCallback(ModelVersion modelVersion, ModelVersion.ModelEntry entry, LobHandler lobHandler) {
        return new ModelStoreInsertPreparedStatementCallback(lobHandler, modelVersion, entry);
    }

    public static String readVersionStatement(String tableName, String name, Version version) {
        return "SELECT " + NAME + ", " + TYPE + ", " + VERSION + ", " + SIZE + ", " + CREATE_TIME + ", " + DATA +
                " FROM " + tableName + " WHERE " + NAME + "= '" + name + "' AND " + VERSION + "= '" + version + "'";
    }

    public static RowMapper<ModelVersion.ModelVersionBuilder> readVersionRowMapper(ModelVersion.ModelVersionBuilder modelVersionBuilder, LobHandler lobHandler) {
        return (rs, rowNum) ->
                modelVersionBuilder.modelName(rs.getString(1))
                        .version(createVersion(rs.getString(3)))
                        .createTime(rs.getTimestamp(5))
                .addEntry(ModelVersion.ModelEntry.buildEntry()
                        .modelType(rs.getString(2))
                        .size(rs.getInt(4))
                        .data(lobHandler.getBlobAsBinaryStream(rs, 6))
                .build());
    }

    private ModelStoreDaoHelper() {
    }
}
