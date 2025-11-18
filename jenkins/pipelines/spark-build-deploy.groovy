pipeline {
    agent any

    environment {
        SBT_HOME = tool 'SBT'
        DOCKER_REGISTRY = credentials('docker-registry-url')
        SPARK_MASTER = 'spark://spark-master:7077'
        GIT_COMMIT_SHORT = sh(returnStdout: true, script: 'git rev-parse --short HEAD').trim()
    }

    parameters {
        choice(name: 'ENVIRONMENT', choices: ['dev', 'staging', 'production'], description: 'Target environment')
        choice(name: 'JOB_TYPE', choices: ['batch', 'streaming'], description: 'Spark job type to deploy')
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

        stage('Build Spark Jobs') {
            steps {
                dir('spark-jobs') {
                    script {
                        sh """
                            sbt clean compile assembly ${params.SKIP_TESTS ? '' : 'test'}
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
                dir('spark-jobs') {
                    sh 'sbt test'
                }
            }
            post {
                always {
                    junit 'spark-jobs/target/test-reports/**/*.xml'
                }
            }
        }

        stage('Build Docker Image') {
            steps {
                script {
                    def imageName = "${DOCKER_REGISTRY}/pravi-spark-jobs:${GIT_COMMIT_SHORT}"
                    sh """
                        docker build -t ${imageName} -f spark-jobs/Dockerfile spark-jobs/
                        docker tag ${imageName} ${DOCKER_REGISTRY}/pravi-spark-jobs:latest
                    """
                }
            }
        }

        stage('Push to Registry') {
            steps {
                script {
                    docker.withRegistry("https://${DOCKER_REGISTRY}", 'docker-credentials') {
                        sh """
                            docker push ${DOCKER_REGISTRY}/pravi-spark-jobs:${GIT_COMMIT_SHORT}
                            docker push ${DOCKER_REGISTRY}/pravi-spark-jobs:latest
                        """
                    }
                }
            }
        }

        stage('Deploy to Spark Cluster') {
            steps {
                script {
                    def jarFile = "spark-jobs/target/scala-2.12/pravi-spark-jobs-1.0.0.jar"
                    def mainClass = params.JOB_TYPE == 'batch' ?
                        'com.pravi.spark.BatchProcessingJob' :
                        'com.pravi.spark.StreamingJob'

                    sh """
                        spark-submit \
                            --master ${SPARK_MASTER} \
                            --deploy-mode cluster \
                            --class ${mainClass} \
                            --name "Pravi-${params.JOB_TYPE}-${params.ENVIRONMENT}" \
                            --conf spark.executor.instances=2 \
                            --conf spark.executor.memory=2g \
                            --conf spark.executor.cores=2 \
                            --conf spark.driver.memory=1g \
                            --conf spark.kubernetes.namespace=pravi-${params.ENVIRONMENT} \
                            --conf spark.kubernetes.container.image=${DOCKER_REGISTRY}/pravi-spark-jobs:${GIT_COMMIT_SHORT} \
                            --conf spark.kubernetes.authenticate.driver.serviceAccountName=spark \
                            ${jarFile}
                    """
                }
            }
        }

        stage('Verify Deployment') {
            steps {
                script {
                    sh """
                        # Check Spark application status
                        sleep 10
                        curl -s http://spark-master:8080/json/ | jq '.activeapps'
                    """
                }
            }
        }

        stage('Update K8s Manifests') {
            when {
                expression { params.ENVIRONMENT != 'dev' }
            }
            steps {
                script {
                    sh """
                        # Update image in Kubernetes manifests
                        kubectl set image deployment/spark-worker \
                            spark=${DOCKER_REGISTRY}/pravi-spark-jobs:${GIT_COMMIT_SHORT} \
                            -n pravi-${params.ENVIRONMENT}
                    """
                }
            }
        }
    }

    post {
        success {
            echo "Spark job deployment successful!"
            // Add notification here (Slack, email, etc.)
        }
        failure {
            echo "Spark job deployment failed!"
            // Add notification here
        }
        always {
            cleanWs()
        }
    }
}
