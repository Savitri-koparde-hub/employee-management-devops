// Run only on the trusted Jenkins host configured for this demo.
// Configure Poll SCM in the job. Use the existing job to preserve build numbering.
pipeline {
    agent any
    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '5'))
        timeout(time: 20, unit: 'MINUTES')
    }
    environment {
        IMAGE_NAME = 'savitrik/employee-management'
        NAMESPACE = 'employee-management'
        DEPLOYMENT = 'employee-deployment'
        CONTAINER_NAME = 'employee-app'
        KUBECONFIG = '/var/lib/jenkins/.kube/config'
    }
    stages {
        stage('Git Checkout') {
            steps {
                git branch: 'main',
                    url: 'https://github.com/Savitri-koparde-hub/employee-management-devops.git'
            }
        }
        stage('Maven Compile') {
            steps { sh 'mvn -B clean compile' }
        }
        stage('Unit Testing') {
            steps { sh 'mvn -B test' }
        }
        stage('Package Application') {
            steps { sh 'mvn -B package -DskipTests' }
        }
        stage('Docker Build') {
            steps { sh 'docker build -t "$IMAGE_NAME:build-$BUILD_NUMBER" .' }
        }
        stage('Docker Push') {
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub-credentials',
                    usernameVariable: 'DOCKER_USER', passwordVariable: 'DOCKER_TOKEN')]) {
                    sh '''
                        set +x
                        set -eu
                        DOCKER_CONFIG=$(mktemp -d)
                        export DOCKER_CONFIG
                        trap 'rm -rf "$DOCKER_CONFIG"' EXIT
                        printf '%s' "$DOCKER_TOKEN" | docker login -u "$DOCKER_USER" --password-stdin
                        docker push "$IMAGE_NAME:build-$BUILD_NUMBER"
                    '''
                }
            }
        }
        stage('Kubernetes Deployment') {
            steps {
                sh 'kubectl -n "$NAMESPACE" set image deployment/"$DEPLOYMENT" "$CONTAINER_NAME=$IMAGE_NAME:build-$BUILD_NUMBER"'
            }
        }
        stage('Verify Deployment') {
            steps {
                sh '''
                    kubectl -n "$NAMESPACE" rollout status deployment/"$DEPLOYMENT" --timeout=300s
                    kubectl -n "$NAMESPACE" get deployment "$DEPLOYMENT"
                '''
            }
        }
    }
    post {
        success { echo 'Application deployed successfully!' }
        failure { echo 'Pipeline failed. Check console output.' }
        always { sh 'docker image rm "$IMAGE_NAME:build-$BUILD_NUMBER" || true' }
    }
}
