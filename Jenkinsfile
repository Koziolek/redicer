// CI build of the library: compile, run the quality tools and tests, package the jar.
//
// Deliberately does NOT deploy: no `deploy` goal and no `-Pdeployment` profile (sources/javadoc jars,
// GPG signing and the Maven Central upload are handled by release.sh). The SonarQube analysis is
// disabled.
//
// Job: "Pipeline script from SCM" (NOT an inline "Pipeline script": an inline script replaces this file
// and the build finishes SUCCESS without running any stage). Git, repository
// https://nginx-proxy/forgejo/koziolek/redicer.git, credentials 'forgejo-jenkins' (Forgejo token),
// branch */master, Script Path: Jenkinsfile.
// Trigger: webhook from Forgejo. The first stage checks out origin again for the full workspace.
//
// Requirements: JDK 25 and Maven come from SDKMAN on the Jenkins host. google-java-format (run by
// Spotless) has to support the JDK: version 1.30.0 fails on JDK 27.
pipeline {
    agent any

    options {
        buildDiscarder(logRotator(numToKeepStr: '20', artifactNumToKeepStr: '5'))
        timeout(time: 30, unit: 'MINUTES')
        disableConcurrentBuilds()
        // The checkout is done explicitly (and first) in the "Checkout" stage below.
        skipDefaultCheckout(true)
    }

    environment {
        JAVA_HOME = '/var/jenkins_home/sdkman/candidates/java/25-open'
        MAVEN_HOME = '/var/jenkins_home/sdkman/candidates/maven/3.10.2'
        PATH = "${JAVA_HOME}/bin:${MAVEN_HOME}/bin:${env.PATH}"
        MAVEN_ARGS = '-B -ntp'
        // origin on Forgejo, reached over HTTPS through nginx-proxy (same access as the blog job).
        FORGEJO_URL = 'https://nginx-proxy/forgejo/koziolek/redicer.git'
        FORGEJO_CREDENTIALS_ID = 'forgejo-jenkins'
        GIT_SSL_NO_VERIFY = 'true' // untrusted internal certificates
    }

    stages {
        stage('Checkout') {
            steps {
                // BRANCH_NAME is set by multibranch jobs; a plain pipeline job builds master.
                checkout([
                        $class: 'GitSCM',
                        branches: [[name: "*/${env.BRANCH_NAME ?: 'master'}"]],
                        userRemoteConfigs: [[url: env.FORGEJO_URL, credentialsId: env.FORGEJO_CREDENTIALS_ID]]
                ])
                sh 'git log -1 --oneline'
            }
        }

        stage('Versions') {
            steps {
                sh 'test -x "$JAVA_HOME/bin/java"'
                sh 'test -x "$MAVEN_HOME/bin/mvn"'
                sh 'java -version'
                sh 'mvn -version'
            }
        }

        stage('Build and test') {
            steps {
                // `verify`, never `deploy`. The sonar-local profile is switched off explicitly in case
                // the Maven settings on the host activate it.
                sh "mvn clean verify -P '!sonar-local'"
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true
                }
            }
        }
    }

    post {
        success {
            archiveArtifacts artifacts: 'target/redicer-*.jar', fingerprint: true
        }
        cleanup {
            deleteDir()
        }
    }
}
