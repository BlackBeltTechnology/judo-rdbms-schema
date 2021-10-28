package hu.blackbelt.judo.rdbms.schema.modelstore;

import com.vdurmont.semver4j.Semver;

public class SemverFactory  {
    public static Semver createSemver(String value) {
        Semver semver = new Semver(value);
        String[] parts = value.split("\\.");
        if (parts.length == 4) {
            semver = semver.withSuffix(parts[3]);
        }
        return semver;
    }
}
