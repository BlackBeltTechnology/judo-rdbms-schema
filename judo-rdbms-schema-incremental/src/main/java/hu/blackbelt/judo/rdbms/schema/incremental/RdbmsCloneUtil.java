package hu.blackbelt.judo.rdbms.schema.incremental;

import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMIResource;

import java.util.HashMap;
import java.util.Map;

import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.buildRdbmsModel;
import static hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport.rdbmsModelResourceSupportBuilder;

public class RdbmsCloneUtil {

    public static RdbmsModel cloneRdbms(RdbmsModel model, String postfix) {
        RdbmsModel clonedModel = buildRdbmsModel()
                .name(model.getName())
                .version(model.getVersion())
                .build();

        RdbmsModelResourceSupport modelResourceSupport = rdbmsModelResourceSupportBuilder()
                .resourceSet(model.getResourceSet())
                .uri(org.eclipse.emf.common.util.URI.createURI("rdbms:" + model.getName()))
                .build();

        String appended = "";
        if (postfix != null && postfix.trim() != "") {
            appended = "_" + postfix;
        }

        String finalAppended = appended;
        Map<EObject, EObject> objectMap = new HashMap<>();

        @SuppressWarnings("serial")
        EcoreUtil.Copier copier = new EcoreUtil.Copier() {
            @Override
            public EObject copy(EObject eObject) {
                EObject newInstance = super.copy(eObject);
                objectMap.put(eObject, newInstance);
                return newInstance;
            }
        };

        EObject cloned = copier.copy(modelResourceSupport.getStreamOfRdbmsRdbmsModel().findFirst().get());
        copier.copyReferences();

        clonedModel.getResource().getContents()
                .add(cloned);

        objectMap.forEach((eObject, newInstance) -> {
            if (eObject.eResource() instanceof XMIResource && newInstance.eResource() instanceof XMIResource) {
                XMIResource newXmiResource = (XMIResource) newInstance.eResource();
                newXmiResource.setID(newInstance, ((XMIResource) eObject.eResource()).getID(eObject) + finalAppended);
            }
        });

       return clonedModel;
    }
}
