# Employee Management System

A Spring Boot employee directory running on AWS EC2 with K3s, MySQL and a Jenkins delivery pipeline. Users can add an employee, view the directory, search by ID, update a record and delete it.

The deployment exercise followed a visible change to the page heading. Jenkins detected the GitHub commit, built a new image and rolled it out to two application pods. Rolling back restored the original heading. Deploying the newer image brought the change back.

## Run locally

Install JDK 21 and Maven. From the repository root, run the following commands.

~~~sh
mvn clean package
java -jar target/directory.jar
~~~

Open [the directory](http://localhost:8081) and try adding a fictional employee. Save the generated ID to search, edit and delete the record. Local runs use a file-backed H2 database in `data/`. Tests use an isolated in-memory database. Stop the server with Ctrl+C.

**Demo only.** The app has no authentication. Keep it private and use fictional data. Never publish employee details, passwords, access tokens or kubeconfig files.

## Architecture

~~~mermaid
flowchart TD
    Git[GitHub main] -->|Poll SCM| J[Jenkins on EC2]
    J -->|Maven tests and package| D[Docker build]
    D -->|Push versioned image| H[Docker Hub]
    J -->|Update image via private API| K[K3s Deployment]
    subgraph Node[Single K3s node on EC2]
        K --> A[Spring Boot pod A]
        K --> B[Spring Boot pod B]
        S[employee-service] -->|8081| A
        S -->|8081| B
        A --> M[mysql-service]
        B --> M
        M -->|3306| DB[MySQL StatefulSet]
        DB --> V[Local persistent volume]
    end
    H -->|Image pull| Node
    User[Browser] -->|NodePort 30007| S
~~~

The [Dockerfile](Dockerfile) packages the tested JAR in a Java 21 runtime image and runs it as UID 10001. The [application configuration](src/main/resources/application-mysql.properties) connects to `mysql-service`. Both replicas share the same database.

## REST API

| Method | Path | Operation |
| --- | --- | --- |
| POST | `/api/employees` | Add a record and generate an ID |
| GET | `/api/employees` | List employees |
| GET | `/api/employees/{id}` | Find one employee |
| PUT | `/api/employees/{id}` | Replace employee details |
| DELETE | `/api/employees/{id}` | Delete the record |

Example JSON for POST or PUT

~~~json
{"name":"Mira Rao","email":"mira@example.org","department":"Engineering","designation":"Trainee","salary":30000}
~~~

Invalid fields return HTTP 400, a missing employee returns 404 and duplicate email addresses return 409. See the [automated tests](src/test/java/ems/DirectoryTest.java).

## Bootstrap a fresh K3s cluster

Use Bash, OpenSSL and kubectl with an authorized cluster context. Check `kubectl config current-context` first. These manifests assume the `local-path` storage class, a free NodePort 30007 and access to the published image. For your own fork, replace the repository URL and Docker Hub namespace in the Jenkinsfile and select your own available image in the Deployment.

Create the namespace and generate credentials only for a **new** database. Keep a protected backup of the credentials. Replacing the Secret alone will not reset passwords on an initialized MySQL volume.

~~~bash
kubectl apply -f k8s/namespace.yaml
export NS=employee-management
(
  set -euo pipefail
  root_pass=$(openssl rand -hex 24)
  app_pass=$(openssl rand -hex 24)
  printf 'MYSQL_ROOT_PASSWORD=%s\nMYSQL_USER=employeeuser\nMYSQL_PASSWORD=%s\n' "$root_pass" "$app_pass" |
    kubectl -n "$NS" create secret generic mysql-secret --from-env-file=/dev/stdin
)
~~~

In the same shell, start the database first. A pending claim is expected until the scheduler places the MySQL pod.

~~~bash
kubectl apply -f k8s/mysql-pvc.yaml -f k8s/mysql-service.yaml -f k8s/mysql-statefulset.yaml
kubectl -n "$NS" rollout status statefulset/mysql --timeout=300s
kubectl -n "$NS" get pvc
~~~

After MySQL is ready and the claim is bound, deploy the application.

~~~bash
kubectl apply -f k8s/configmap.yaml -f k8s/deployment.yaml -f k8s/service.yaml
kubectl -n "$NS" rollout status deployment/employee-deployment --timeout=300s
kubectl -n "$NS" get pods,svc
kubectl -n "$NS" port-forward service/employee-service 8082:80
~~~

Open [the forwarded application](http://localhost:8082) on the machine running kubectl. For the EC2 demo, restrict TCP 30007 to your current IP. Keep MySQL internal. The health check is `/actuator/health`.

**Existing clusters:** Jenkins updates the image after bootstrap. Reapplying `deployment.yaml` can reset the running release to `build-2`. Review `kubectl diff` and reconcile the image before applying changes. Do not delete the claim or namespace to restart MySQL.

## Jenkins delivery pipeline

The original demo used an inline Pipeline script. [Jenkinsfile](Jenkinsfile) captures the workflow for version control. Committing this file does not change the live job definition.

1. Use a trusted Jenkins executor with Java 21, Maven, Git, Docker and kubectl. Install Pipeline, Git and Credentials Binding. Use HTTPS or an encrypted tunnel for administration. Docker daemon access provides host-level privileges. Keep untrusted jobs off this executor.
2. From the cluster administrator terminal, apply the deployment permissions.

~~~bash
kubectl apply -f k8s/jenkins-sa.yaml -f k8s/jenkins-role.yaml -f k8s/jenkins-rolebinding.yaml
kubectl auth can-i patch deployment/employee-deployment --as=system:serviceaccount:employee-management:jenkins-sa -n employee-management
~~~

3. Allow TCP 6443 from the Jenkins security group. Configure `/var/lib/jenkins/.kube/config` for the private API address, trusted cluster CA and a short-lived `jenkins-sa` token file. Restrict the directory to mode 700 and files to 600, owned by Jenkins. Refresh the token before expiry. Never copy the cluster admin kubeconfig to Jenkins.
4. Store a Docker Hub username and write-enabled access token in Jenkins as a username/password credential with ID `dockerhub-credentials`.
5. Use the existing job to preserve build numbering. Paste the Jenkinsfile into Pipeline script, or choose Pipeline script from SCM with this repository, branch `*/main` and path `Jenkinsfile`. Configure Poll SCM in the job with `* * * * *` for the demo. Run one manual build to establish the checkout.
6. Push a change to main. Jenkins compiles and tests the source, packages the JAR, pushes `build-<number>` to Docker Hub, updates the named Deployment and waits for rollout completion. The cleanup step removes the local image tag.

## Verification and recovery

| Exercise | Observed outcome |
| --- | --- |
| Delete one Spring Boot pod | The ReplicaSet created a replacement and the site stayed accessible during the check. |
| Recreate the MySQL pod | The saved test record survived on the existing claim. |
| Push a heading change | Poll SCM triggered Build 2 and the new heading appeared. |
| Undo the rollout | The previous heading returned. Releasing Build 2 again restored the updated heading. |

Run these checks from the operator terminal. Review the previous revision before using undo. A rollback changes the pod template and leaves database contents untouched.

~~~bash
kubectl -n employee-management rollout history deployment/employee-deployment
kubectl -n employee-management get deployment employee-deployment -o jsonpath='{.spec.template.spec.containers[0].image}{"\n"}'
~~~

For an intentional rollback during a supervised demo, pause competing releases and run:

~~~bash
kubectl -n employee-management rollout undo deployment/employee-deployment
kubectl -n employee-management rollout status deployment/employee-deployment --timeout=300s
~~~

## Limits

Both replicas run on one node. Node failure can interrupt the whole service, and the local volume depends on that node's disk. A single MySQL pod also causes a brief outage during database restarts. Before handling real data, add access controls, TLS, backups with restore tests, multi-node capacity and isolated build agents. Deployment patch rights can indirectly expose workload credentials. Restrict who can edit the pipeline and push to main.
