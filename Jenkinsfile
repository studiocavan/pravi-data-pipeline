pipeline {
    agent any

    environment {
        DOCKER_REGISTRY = credentials('docker-registry-url')
        GIT_COMMIT_SHORT = sh(returnStdout: true, script: 'git rev-parse --short HEAD').trim()
    }

    parameters {
        choice(name: 'COMPONENT', choices: ['all', 'flink', 'spark', 'infrastructure'], description: 'Component to build and deploy')
        choice(name: 'ENVIRONMENT', choices: ['dev', 'staging', 'production'], description: 'Target environment')
        booleanParam(name: 'SKIP_TESTS', defaultValue: false, description: 'Skip running tests')
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Lint and Validate') {
            parallel {
                stage('Validate Kubernetes Manifests') {
                    steps {
                        sh '''
                            # Validate all Kubernetes YAML files
                            find kubernetes -name "*.yaml" -exec kubectl apply --dry-run=client -f {} \\;
                        '''
                    }
                }

                stage('Validate Docker Compose') {
                    steps {
                        sh '''
                            docker-compose -f docker/docker-compose.yml config
                            docker-compose -f docker/docker-compose.dev.yml config
                        '''
                    }
                }
            }
        }

        stage('Build Flink Jobs') {
            when {
                expression { params.COMPONENT == 'all' || params.COMPONENT == 'flink' }
            }
            steps {
                build job: 'flink-build-deploy',
                    parameters: [
                        string(name: 'ENVIRONMENT', value: params.ENVIRONMENT),
                        booleanParam(name: 'SKIP_TESTS', value: params.SKIP_TESTS),
                        string(name: 'BRANCH', value: env.BRANCH_NAME)
                    ]
            }
        }

        stage('Build Spark Jobs') {
            when {
                expression { params.COMPONENT == 'all' || params.COMPONENT == 'spark' }
            }
            steps {
                build job: 'spark-build-deploy',
                    parameters: [
                        string(name: 'ENVIRONMENT', value: params.ENVIRONMENT),
                        string(name: 'JOB_TYPE', value: 'batch'),
                        booleanParam(name: 'SKIP_TESTS', value: params.SKIP_TESTS),
                        string(name: 'BRANCH', value: env.BRANCH_NAME)
                    ]
            }
        }

        stage('Deploy Infrastructure') {
            when {
                expression { params.COMPONENT == 'all' || params.COMPONENT == 'infrastructure' }
            }
            steps {
                script {
                    sh """
                        # Apply namespace
                        kubectl apply -f kubernetes/namespaces/pravi-namespace.yaml

                        # Deploy Kafka
                        kubectl apply -f kubernetes/kafka/ -n pravi-${params.ENVIRONMENT}

                        # Deploy Flink
                        kubectl apply -f kubernetes/flink/ -n pravi-${params.ENVIRONMENT}

                        # Deploy Spark
                        kubectl apply -f kubernetes/spark/ -n pravi-${params.ENVIRONMENT}

                        # Deploy Jenkins
                        if [ "${params.ENVIRONMENT}" == "production" ]; then
                            kubectl apply -f kubernetes/jenkins/ -n pravi-${params.ENVIRONMENT}
                        fi
                    """
                }
            }
        }

        stage('Integration Tests') {
            when {
                expression { !params.SKIP_TESTS && params.ENVIRONMENT == 'dev' }
            }
            steps {
                echo "Running integration tests..."
                // Add integration test commands here
            }
        }

        stage('Update ArgoCD') {
            when {
                expression { params.ENVIRONMENT != 'dev' }
            }
            steps {
                script {
                    sh """
                        # Sync ArgoCD applications
                        argocd app sync pravi-kafka --force
                        argocd app sync pravi-flink --force
                        argocd app sync pravi-spark --force
                    """
                }
            }
        }
    }

    post {
        success {
            echo "Pipeline completed successfully!"
            // Send notification
        }
        failure {
            echo "Pipeline failed!"
            // Send notification
        }
        always {
            cleanWs()
        }
    }
}
