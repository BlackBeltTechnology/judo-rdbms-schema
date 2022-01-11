package hu.blackbelt.judo.rdbms.schema.modelstore;

import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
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
