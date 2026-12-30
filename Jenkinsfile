pipeline {
    agent any
    options {
        timestamps()
    }
    stages {
        stage('Build and test') {
            steps {
                sh './mvnw -B clean verify'
            }
        }
        stage('Archive WAR') {
            steps {
                archiveArtifacts artifacts: 'target/treasury-billing.war', fingerprint: true
            }
        }
        stage('OWASP ZAP baseline') {
            when {
                environment name: 'RUN_ZAP', value: 'true'
            }
            steps {
                sh 'bash scripts/zap-baseline.sh'
            }
            post {
                always {
                    archiveArtifacts artifacts: 'zap-report.html', allowEmptyArchive: true
                }
            }
        }
    }
}
