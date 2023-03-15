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

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.support.AbstractLobCreatingPreparedStatementCallback;
import org.springframework.jdbc.support.lob.LobCreator;
import org.springframework.jdbc.support.lob.LobHandler;

import java.sql.PreparedStatement;
import java.sql.SQLException;

public class ModelStoreInsertPreparedStatementCallback extends AbstractLobCreatingPreparedStatementCallback {
    private final ModelVersion version;
    private final ModelVersion.ModelEntry entry;

    public ModelStoreInsertPreparedStatementCallback(LobHandler lobHandler, ModelVersion version, ModelVersion.ModelEntry entry) {
        super(lobHandler);
        this.version = version;
        this.entry = entry;
    }

    /**
     * Inserts value to parameters.
     <column name="NAME" type="VARCHAR(255)">
     <constraints nullable="false" primaryKey="true" primaryKeyName="${table-name}_PK"/>
     </column>
     <column name="TYPE" type="VARCHAR(255)">
     <constraints nullable="false" primaryKey="true" primaryKeyName="${table-name}_PK"/>
     </column>
     <column name="VERSION" type="VARCHAR(255)">
     <constraints nullable="true" primaryKey="true" primaryKeyName="${table-name}_PK"/>
     </column>
     <column name="DATA" type="BLOB">
     <constraints nullable="false"/>
     </column>
     <column name="SIZE" type="BIGINT">
     <constraints nullable="false"/>
     </column>
     <column name="CREATE_TIME" type="TIMESTAMP">
     <constraints nullable="false"/>
     </column>

     *    INSERT INTO MODELSTORE(NAME, TYPE, VERSION, SIZE, CREATE_TIME, DATA)
     *    VALUES(?, ?, ?, ?, ?);
     */
    @Override
    protected void setValues(PreparedStatement ps, LobCreator lobCreator) throws SQLException, DataAccessException {
        ps.setString(1, version.getModelName());
        ps.setString(2, entry.getModelType());
        ps.setString(3, version.getVersion().toString());
        ps.setLong(4, entry.getSize());
        ps.setTimestamp(5, version.getCreateTime());
        lobCreator.setBlobAsBinaryStream(ps, 6, entry.getData(), (int) entry.getSize());
    }
}
