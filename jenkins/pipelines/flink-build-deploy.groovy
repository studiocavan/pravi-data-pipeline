pipeline {
    agent any

    environment {
        GRADLE_HOME = tool 'Gradle'
        DOCKER_REGISTRY = credentials('docker-registry-url')
        DOCKER_CREDENTIALS = credentials('docker-credentials')
        FLINK_JOBMANAGER = 'http://flink-jobmanager:8081'
        GIT_COMMIT_SHORT = sh(returnStdout: true, script: 'git rev-parse --short HEAD').trim()
    }

    parameters {
        choice(name: 'ENVIRONMENT', choices: ['dev', 'staging', 'production'], description: 'Target environment')
        booleanParam(name: 'SKIP_TESTS', defaultValue: false, description: 'Skip running tests')
        string(name: 'BRANCH', defaultValue: 'main', description: 'Git branch to build')
    }

    stages {
        stage('Checkout') {
            steps {
                checkout([
                    $class: 'GitSCM',
                    branches: [[name: "*/${params.BRANCH}"]],
                    userRemoteConfigs: [[url: 'https://github.com/yourusername/pravi-data-pipeline.git']]
                ])
            }
        }

        stage('Build Flink Jobs') {
            steps {
                dir('flink-jobs') {
                    script {
                        sh """
                            chmod +x gradlew
                            ./gradlew clean build shadowJar ${params.SKIP_TESTS ? '-x test' : ''}
                        """
                    }
                }
            }
        }

        stage('Run Tests') {
            when {
                expression { !params.SKIP_TESTS }
            }
            steps {
                dir('flink-jobs') {
                    sh './gradlew test'
                }
            }
            post {
                always {
                    junit 'flink-jobs/build/test-results/**/*.xml'
                }
            }
        }

        stage('Build Docker Image') {
            steps {
                script {
                    def imageName = "${DOCKER_REGISTRY}/pravi-flink-jobs:${GIT_COMMIT_SHORT}"
                    sh """
                        docker build -t ${imageName} -f flink-jobs/Dockerfile flink-jobs/
                        docker tag ${imageName} ${DOCKER_REGISTRY}/pravi-flink-jobs:latest
                    """
                }
            }
        }

        stage('Push to Registry') {
            steps {
                script {
                    docker.withRegistry("https://${DOCKER_REGISTRY}", 'docker-credentials') {
                        sh """
                            docker push ${DOCKER_REGISTRY}/pravi-flink-jobs:${GIT_COMMIT_SHORT}
                            docker push ${DOCKER_REGISTRY}/pravi-flink-jobs:latest
                        """
                    }
                }
            }
        }

        stage('Deploy to Flink') {
            steps {
                script {
                    def jarFile = "flink-jobs/build/libs/pravi-flink-job-1.0.0.jar"
                    sh """
                        # Upload and submit job to Flink
                        curl -X POST -H "Content-Type: application/x-java-archive" \
                             -F "jarfile=@${jarFile}" \
                             ${FLINK_JOBMANAGER}/jars/upload

                        # Start the job
                        JAR_ID=\$(curl -s ${FLINK_JOBMANAGER}/jars | jq -r '.files[-1].id')
                        curl -X POST ${FLINK_JOBMANAGER}/jars/\${JAR_ID}/run \
                             -H "Content-Type: application/json" \
                             -d '{
                                "entryClass": "com.pravi.flink.StreamingJobKt",
                                "programArgs": "",
                                "parallelism": 2,
                                "savepointPath": null,
                                "allowNonRestoredState": false
                             }'
                    """
                }
            }
        }

        stage('Update Kubernetes') {
            when {
                expression { params.ENVIRONMENT != 'dev' }
            }
            steps {
                script {
                    sh """
                        kubectl set image deployment/flink-jobmanager \
                            flink=${DOCKER_REGISTRY}/pravi-flink-jobs:${GIT_COMMIT_SHORT} \
                            -n pravi-${params.ENVIRONMENT}
                    """
                }
            }
        }

        stage('Verify Deployment') {
            steps {
                script {
                    sh """
                        # Check if job is running
                        sleep 10
                        curl -s ${FLINK_JOBMANAGER}/jobs | jq '.jobs[] | select(.status=="RUNNING")'
                    """
                }
            }
        }
    }

    post {
        success {
            echo "Flink job deployment successful!"
            // Add notification here (Slack, email, etc.)
        }
        failure {
            echo "Flink job deployment failed!"
            // Add notification here
        }
        always {
            cleanWs()
        }
    }
}
