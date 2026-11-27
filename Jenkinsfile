pipeline {
    agent any

    // Poll GitHub every 2 minutes instead of a webhook (H spreads load)
    triggers {
        pollSCM('H/2 * * * *')
    }

    options {
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 30, unit: 'MINUTES')
        disableConcurrentBuilds()
        timestamps()
    }

    tools {
        jdk   'jdk21'
        maven 'maven3'
    }

    environment {
        DOCKERHUB      = credentials('docker-key')   // gives DOCKERHUB_USR / DOCKERHUB_PSW
        GITHUB         = credentials('git-password')      // gives GITHUB_USR / GITHUB_PSW
        IMAGE_NAME     = "govind2409/jenkins-pipeline-image/demo"           // change
        IMAGE_TAG      = "${BUILD_NUMBER}"
        MANIFEST_REPO  = "https://github.com/govindnraj24/demo-app-manifests-.git"  // change
        MAIL_TO        = "you@example.com"                // change
    }

    stages {

        stage('Checkout') {
            steps {
                checkout scm      // same repo/branch the job is configured with
            }
        }

        stage('Maven Build & Test') {
            steps {
                sh 'mvn clean package'
            }
            post {
                always {
                    junit 'target/surefire-reports/*.xml'
                }
            }
        }

        stage('SonarQube Analysis + Quality Gate') {
            steps {
                withSonarQubeEnv('sonarqube') {
                    sh 'mvn org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.projectKey=demo-app'
                      mvn sonar:sonar \
                        -Dsonar.projectKey=demo-app \
                        -Dsonar.qualitygate.wait=true \
                        -Dsonar.qualitygate.timeout=300
                    '''
                }
            }
        }

        stage('Docker Build') {
            steps {
                sh 'docker build -t ${IMAGE_NAME}:${IMAGE_TAG} .'
            }
        }

        stage('Trivy Scan') {
            steps {
                sh '''
                  trivy image --no-progress --format table \
                      -o trivy-report.txt ${IMAGE_NAME}:${IMAGE_TAG}
                  trivy image --no-progress --exit-code 1 \
                      --severity CRITICAL ${IMAGE_NAME}:${IMAGE_TAG}
                '''
            }
            post {
                always {
                    archiveArtifacts artifacts: 'trivy-report.txt', allowEmptyArchive: true
                }
            }
        }

        stage('Push to DockerHub') {
            steps {
                sh '''
                  echo "$DOCKERHUB_PSW" | docker login -u "$DOCKERHUB_USR" --password-stdin
                  docker push ${IMAGE_NAME}:${IMAGE_TAG}
                  docker logout
                '''
            }
        }

        stage('Update Manifest Repo') {
            when {
                branch 'main'      // only deploy from main (needs Multibranch); remove for a plain Pipeline job
            }
            steps {
                sh '''
                  rm -rf manifests
                  git clone https://${GITHUB_USR}:${GITHUB_PSW}@${MANIFEST_REPO} manifests
                  cd manifests

                  sed -i "s|image: .*/demo-app:.*|image: ${IMAGE_NAME}:${IMAGE_TAG}|" deployment.yaml
                  sed -i "s|value: \\".*\\"  # APP_VERSION|value: \\"${IMAGE_TAG}\\"  # APP_VERSION|" deployment.yaml

                  git config user.email "jenkins@ci.local"
                  git config user.name  "Jenkins"
                  git add deployment.yaml
                  git diff --cached --quiet || git commit -m "Update demo-app image to ${IMAGE_TAG}"
                  git push origin main
                '''
            }
        }
    }

    post {
        success {
            emailext(
                to: "${MAIL_TO}",
                subject: "SUCCESS: ${JOB_NAME} #${BUILD_NUMBER}",
                body: """<p>Build <b>#${BUILD_NUMBER}</b> succeeded.</p>
                         <p>Image: ${IMAGE_NAME}:${IMAGE_TAG}</p>
                         <p>Manifest updated, ArgoCD will deploy.</p>
                         <p><a href='${BUILD_URL}'>Open build</a></p>""",
                mimeType: 'text/html',
                attachmentsPattern: 'trivy-report.txt'
            )
        }
        failure {
            emailext(
                to: "${MAIL_TO}",
                subject: "FAILED: ${JOB_NAME} #${BUILD_NUMBER}",
                body: "<p>Build failed. <a href='${BUILD_URL}console'>Console output</a></p>",
                mimeType: 'text/html',
                attachLog: true
            )
        }
        always {
            sh 'docker rmi ${IMAGE_NAME}:${IMAGE_TAG} || true'
            cleanWs()
        }
    }
}
