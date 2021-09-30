INSTANCE_NAME=keycloak-doors

# Test running instance is presented or doesn't
INSTANCE_RUNNING=$(docker ps | grep $INSTANCE_NAME | sed -e 's/^[[:space:]]*//')
INSTANCE_EXIST=$(docker ps -a | grep $INSTANCE_NAME | sed -e 's/^[[:space:]]*//')


if [ ! -z "$INSTANCE_RUNNING" ]; then
  echo "Instance is running, stopping..."
  docker stop $INSTANCE_NAME
fi


if [ ! -z "$INSTANCE_EXIST" ]; then
  echo "Instance exists, remove..."
  docker rm $INSTANCE_NAME
fi


if [[ $(netstat -anv | grep LISTEN | grep -e "[:.]8080 "  | wc -l) -ge 1 ]];then
  echo "Port 8080 is already used"
  exit 1
fi


docker run -d \
     --name ${INSTANCE_NAME} \
     -e KEYCLOAK_USER=admin \
     -e KEYCLOAK_PASSWORD=judo \
     -v `pwd`/docker/config/keycloak-realm-config/:/opt/jboss/keycloak/realm-config \
     -v `pwd`/certs.jks:/truststore.jks \
     -p 8080:8080 \
     -it quay.io/keycloak/keycloak \
     -b 0.0.0.0 \
     -Djboss.http.port=8080 \
     -Dkeycloak.profile.feature.upload_scripts=enabled \
     -Dkeycloak.migration.action=import \
     -Dkeycloak.migration.provider=dir \
     -Dkeycloak.migration.dir=/opt/jboss/keycloak/realm-config \
     -Dkeycloak.migration.strategy=IGNORE_EXISTING \
     -Dkeycloak.migration.dir=/opt/jboss/keycloak/realm-config  -Dkeycloak.migration.strategy=IGNORE_EXISTING \
     -Djavax.net.ssl.trustStore=/truststore.jks -Djavax.net.ssl.trustStorePassword=changeit

#docker run -d \
#     --name ${INSTANCE_NAME} \
#     -v `pwd`/docker/config/keycloak-realm-config/:/opt/jboss/keycloak/realm-config \
#     -v `pwd`/certs.jks:/opt/bitnami/keycloak/certs/truststore.jks \
#     -e KEYCLOAK_EXTRA_ARGS="-Dkeycloak.profile.feature.upload_scripts=enabled -Dkeycloak.migration.action=import -Dkeycloak.migration.provider=dir -Dkeycloak.migration.dir=/opt/jboss/keycloak/realm-config  -Dkeycloak.migration.strategy=IGNORE_EXISTING -Djavax.net.ssl.trustStore=/opt/bitnami/keycloak/certs/truststore.jks -Djavax.net.ssl.trustStorePassword=changeit" \
#     -e KEYCLOAK_DATABASE_HOST=host.docker.internal \
#     -e KEYCLOAK_DATABASE_USER=judo \
#     -e KEYCLOAK_DATABASE_PASSWORD=judo \
#     -e KEYCLOAK_DATABASE_NAME=judo \
#     -e KEYCLOAK_ADMIN_USER=admin \
#     -e KEYCLOAK_ADMIN_PASSWORD=judo \
#     -e KEYCLOAK_TLS_TRUSTSTORE_FILE=/opt/bitnami/keycloak/certs/truststore.jks \
#     -e KEYCLOAK_TLS_TRUSTSTORE_PASSWORD=changeit \
#     -p 8080:8080 \
#     -it bitnami/keycloak:latest


#     -e KEYCLOAK_TLS_TRUSTSTORE_FILE=/opt/bitnami/keycloak/certs/truststore.jks \
#     -e KEYCLOAK_TLS_TRUSTSTORE_PASSWORD=changeit \
#     -v `pwd`/docker/config/keycloak-realm-config/:/opt/jboss/keycloak/realm-config \
#     -v `pwd`certs.jks/opt/bitnami/keycloak/certs/truststore.jks \

#     -b 0.0.0.0 \
#     -Djboss.http.port=8080 \
#     -Dkeycloak.profile.feature.upload_scripts=enabled \
#     -Dkeycloak.migration.action=import \
#     -Dkeycloak.migration.provider=dir \
#     -Dkeycloak.migration.dir=/opt/jboss/keycloak/realm-config \
#     -Dkeycloak.migration.strategy=IGNORE_EXISTING

