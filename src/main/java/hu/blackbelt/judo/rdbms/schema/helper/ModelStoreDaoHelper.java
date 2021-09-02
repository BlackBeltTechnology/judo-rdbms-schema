package hu.blackbelt.judo.rdbms.schema.helper;

import hu.blackbelt.judo.rdbms.schema.ModelVersion;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.lob.LobHandler;

public final class ModelStoreDaoHelper {
    public static final String NAME = "NAME";
    public static final String TYPE = "TYPE";
    public static final String VERSION = "VERSION";
    public static final String DATA = "DATA";
    public static final String SIZE = "SIZE";
    public static final String CREATE_TIME = "CREATE_TIME";

    public static String checkVersionExistsStatement(String tableName, String name, String version) {
        return "SELECT count(*) FROM " + tableName + " WHERE " + NAME + " = '" + name + "' AND " + VERSION + " = '" + version +"';";
    }
    public static RowMapper<Boolean> checkVersionExistsRowMapper() {
        return (rs, rowNum) -> rs.getInt(1) > 0;
    }

    public static String latestVersionStatement(String tableName, String name) {
        return "SELECT max(" + VERSION + ") FROM " + tableName + " WHERE " + NAME + "='" + name + "';";
    }
    public static RowMapper<String> latestVersionRowMapper() {
        return (rs, rowNum) -> rs.getString(1);
    }

    public static String insertStatement(String tableName) {
        return "INSERT INTO " + tableName +
                " (" + NAME + "," + TYPE + "," + VERSION + "," + SIZE + "," + CREATE_TIME + "," + DATA + ")"
            + "VALUES(?, ?, ?, ?, ?, ?);";}

    public static PreparedStatementCallback insertPreparedStatementCallback(ModelVersion modelVersion, ModelVersion.ModelEntry entry, LobHandler lobHandler) {
        return new ModelStoreInsertPreparedStatementCallback(lobHandler, modelVersion, entry);
    }

    public static String readVersionStatement(String tableName, String name, String version) {
        return "SELECT " + NAME + ", " + TYPE + ", " + VERSION + ", " + SIZE + ", " + CREATE_TIME + ", " + DATA +
                " FROM " + tableName + " WHERE " + NAME + "= '" + name + "' AND " + VERSION + "= '" + version + "'";
    }

    public static RowMapper<ModelVersion.ModelVersionBuilder> readVersionRowMapper(ModelVersion.ModelVersionBuilder modelVersionBuilder, LobHandler lobHandler) {
        return (rs, rowNum) ->
                modelVersionBuilder.modelName(rs.getString(1))
                        .version(rs.getString(3))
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
