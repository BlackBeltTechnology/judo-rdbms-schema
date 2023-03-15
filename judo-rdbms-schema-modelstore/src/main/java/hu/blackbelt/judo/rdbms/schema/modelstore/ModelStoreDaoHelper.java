package hu.blackbelt.judo.rdbms.schema.modelstore;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Store
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 * 
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 * 
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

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
