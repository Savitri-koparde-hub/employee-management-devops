# Employee Management System

For a laptop demo use Java 21 and run java -jar directory.jar in this folder.
Visit http://localhost:8081 and keep the terminal open. Ctrl+C stops it.
Local H2 records stay in data/ when you restart in the same folder.
Use fictional data only. This classroom app has no authentication.

## Walkthrough
1. Add Mira Rao, mira@example.org, Cloud, Trainee, 30000. Note the generated ID.
2. View all, then search for her ID. Edit the designation to Engineer.
3. Refresh to verify storage. Delete the record, then search again.
4. Try submitting the same email twice to see the conflict response.

## Build from source
Use JDK 21 and Maven. Run mvn clean package then java -jar target/directory.jar.
The root directory.jar is the prebuilt demo. Use the target copy after edits.
Commit pom.xml, src, Dockerfile, .dockerignore, .gitignore and README.md to Git.
Keep JAR files, credentials and data out of Git.

## Trace a request
Read src/main/resources/static/index.html for the form and fetch calls.
POST and GET use /api/employees. GET, PUT and DELETE use /api/employees/{id}.
In src/main/java/ems, EmployeeController handles HTTP, Employee validates fields,
EmployeeService manages transactions and EmployeeRepository executes parameterized SQL.
schema.sql creates the table. The tests use an isolated in-memory H2 database.

## Deployment phase
Build with docker build -t employee-app:v1 . after Maven succeeds.
The runtime image reuses the tested JAR to save space on Jenkins.
It expects a MySQL service named mysql-service on 3306 with database employees.
Supply DB_USER and DB_PASSWORD through a Kubernetes Secret. Use a dedicated application
user with table creation and CRUD privileges on this database only.
Map the Service to targetPort 8081. Probe /actuator/health/readiness and
/actuator/health/liveness. Keep access restricted. Cluster setup is a separate step.
