# Faela app image — Payara Micro 7 (Jakarta EE 11) on JDK 25.
#
# This packages the already-built WARs. Build them first from the repo root:
#   mvn -pl karchan,karchangame,karchanpersonal -am package -DskipTests
# then `docker compose build app`. (A future multi-stage variant can build the
# WARs inside the image once frontend-maven-plugin lands — Task 4.)
#
# Build context is the repo root (see compose.yaml), so COPY paths are
# repo-relative.
FROM payara/micro:7.2026.7-jdk25

# Two directories the app writes to / serves from must exist up front:
#  - altdocroot: the karchan war maps /images, /sound, ... here via
#    ${MPCONFIG=faela.alternative.docroot} in payara-web.xml; the context
#    fails to start if it is missing (empty for dev; real deployments point it
#    at the served static assets).
#  - temp: the game writes a per-player <name>.log here. The path is
#    Constants.getMudfilepath() = ${user.home}/temp, and user.home is
#    /opt/payara in this image. createNewFile() does NOT create parent dirs, so
#    without this every enter/play 500s ("Error creating logfile ... in
#    /opt/payara/temp"). Override the base with -Dmmud.base.path=... elsewhere.
USER root
RUN mkdir -p /opt/payara/altdocroot /opt/payara/temp \
    && chown payara:payara /opt/payara/altdocroot /opt/payara/temp
USER payara

# MariaDB JDBC driver, fetched reproducibly from Maven Central (ADD runs as root
# at build time). Added to Payara's classpath at boot via --addlibs.
ADD --chown=payara:payara \
    https://repo1.maven.org/maven2/org/mariadb/jdbc/mariadb-java-client/3.5.2/mariadb-java-client-3.5.2.jar \
    /opt/payara/mariadb.jar

# Pool/resource creation for jdbc/mmud.
COPY --chown=payara:payara docker/payara/postboot.asadmin /opt/payara/postboot.asadmin

# The deployed WARs. Context roots come from each war's payara-web.xml:
#   faela-web (/), faela-game (/karchangame), faela-app (/faela-app).
# Player images (/images/player/*) are served by the website war (M8 Task 1).
# faela-app is the merged player+deputy Angular SPA (M8 Task 2).
COPY --chown=payara:payara karchan/target/faela-web.war               /opt/payara/deployments/
COPY --chown=payara:payara karchangame/target/faela-game-*.war        /opt/payara/deployments/
COPY --chown=payara:payara karchanpersonal/target/faela-app.war       /opt/payara/deployments/
