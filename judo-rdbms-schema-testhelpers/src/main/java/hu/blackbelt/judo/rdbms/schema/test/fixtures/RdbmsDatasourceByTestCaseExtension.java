package hu.blackbelt.judo.rdbms.schema.test.fixtures;

import org.junit.jupiter.api.extension.*;

import javax.transaction.Status;

public class RdbmsDatasourceByTestCaseExtension implements BeforeEachCallback, AfterEachCallback, ParameterResolver {

    private RdbmsDatasourceFixture  rdbmsDatasourceFixture =  new RdbmsDatasourceFixture();

    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
        return parameterContext.getParameter().getType().isAssignableFrom(RdbmsDatasourceFixture.class);
    }

    @Override
    public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
        return rdbmsDatasourceFixture;
    }

    @Override
    public void afterEach(ExtensionContext extensionContext) throws Exception {
        if (rdbmsDatasourceFixture.getTransactionManager().getStatus() == Status.STATUS_ACTIVE) {
            rdbmsDatasourceFixture.getTransactionManager().commit();
        }
        rdbmsDatasourceFixture.teardownDatasource();
    }

    @Override
    public void beforeEach(ExtensionContext extensionContext) throws Exception {
        rdbmsDatasourceFixture.setupDatasource();
        rdbmsDatasourceFixture.prepareDatasources();
    }
}
