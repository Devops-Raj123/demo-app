# demo-app — Spring Boot + Docker + CI/CD to AWS EC2

A minimal Spring Boot REST app, containerized with Docker, deployed automatically
to an AWS EC2 instance via GitHub Actions whenever you push to `main`.

Endpoints:
- `GET /` → JSON hello message
- `GET /api/status` → health status
- `GET /actuator/health` → Spring Actuator health

---

## 0. Project layout

```
demo-app/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── src/main/java/com/example/demo/DemoApplication.java
├── src/main/java/com/example/demo/controller/HelloController.java
├── src/main/resources/application.properties
└── .github/workflows/ci-cd.yml
```

## 1. Test it locally first

```bash
mvn clean package
java -jar target/demo-app.jar
# or with Docker:
docker build -t demo-app:local .
docker run -p 8080:8080 demo-app:local
curl http://localhost:8080/
```

## 2. Push this project to GitHub

```bash
cd demo-app
git init
git add .
git commit -m "Initial Spring Boot app"
git branch -M main
git remote add origin https://github.com/<your-username>/demo-app.git
git push -u origin main
```

## 3. Create a Docker Hub account/repo (image registry)

1. Sign up at hub.docker.com (or use AWS ECR instead — see note at the end).
2. Create an **access token**: Account Settings → Security → New Access Token.
3. Note your Docker Hub username and the token — you'll add these as GitHub secrets.

## 4. Launch an AWS EC2 instance

1. AWS Console → EC2 → Launch instance.
2. AMI: **Amazon Linux 2023** (or Ubuntu 22.04).
3. Instance type: `t2.micro` (free tier) or `t3.small`.
4. Create/select a key pair (download the `.pem` file — you'll need it).
5. Security group: allow inbound
   - SSH (port 22) from your IP
   - HTTP (port 80) from anywhere (0.0.0.0/0)
6. Launch the instance and note its **public IP / DNS**.

Install Docker on the instance:

```bash
ssh -i your-key.pem ec2-user@<EC2_PUBLIC_IP>

# Amazon Linux 2023
sudo yum update -y
sudo yum install -y docker
sudo systemctl enable docker
sudo systemctl start docker
sudo usermod -aG docker ec2-user
exit
# log back in so the docker group membership takes effect
ssh -i your-key.pem ec2-user@<EC2_PUBLIC_IP>
docker --version
```

## 5. Add GitHub repository secrets

In your GitHub repo → **Settings → Secrets and variables → Actions → New repository secret**, add:

| Secret name           | Value                                          |
|------------------------|-------------------------------------------------|
| `DOCKERHUB_USERNAME`   | your Docker Hub username                        |
| `DOCKERHUB_TOKEN`      | the Docker Hub access token from step 3          |
| `EC2_HOST`             | EC2 public IP or public DNS                      |
| `EC2_USER`             | `ec2-user` (Amazon Linux) or `ubuntu` (Ubuntu)   |
| `EC2_SSH_KEY`          | full contents of your `.pem` private key file    |

To view the `.pem` file contents to paste in:
```bash
cat your-key.pem
```

## 6. How the pipeline works (`.github/workflows/ci-cd.yml`)

On every push to `main`:
1. **build-test** — checks out code, runs `mvn test`, builds the jar.
2. **build-push-image** — builds the Docker image and pushes it to Docker Hub,
   tagged `latest` and with the commit SHA.
3. **deploy** — SSHes into your EC2 instance, pulls the new image, stops/removes
   the old container, and starts the new one on port 80.

You don't run anything manually after this is set up — just `git push`.

## 7. Trigger the pipeline

```bash
git add .
git commit -m "Trigger deploy"
git push origin main
```

Watch it run under your GitHub repo's **Actions** tab. Once green, visit:

```
http://<EC2_PUBLIC_IP>/
http://<EC2_PUBLIC_IP>/api/status
```

## 8. Useful checks on the server

```bash
docker ps                      # confirm the container is running
docker logs demo-app -f        # tail application logs
docker inspect demo-app        # container details
```

---

## Alternative: using AWS ECR instead of Docker Hub

If you'd rather keep the image inside AWS:
1. Create an ECR repository: `aws ecr create-repository --repository-name demo-app`
2. Replace the Docker Hub login/push steps in the workflow with
   `aws-actions/amazon-ecr-login` and push to your ECR URI instead.
3. Add `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, and `AWS_REGION` as GitHub secrets.
4. The EC2 instance's IAM role (or AWS CLI creds) needs `ecr:GetAuthorizationToken`
   and pull permissions to `docker pull` from ECR.

## Alternative: AWS ECS/Fargate instead of a raw EC2 + SSH deploy

For a more production-grade setup, skip the SSH deploy step and instead have
the workflow call `aws ecs update-service --force-new-deployment` against an
ECS service backed by a Fargate task definition pointing at your ECR image.
This avoids managing EC2 patching/scaling yourself. Happy to generate that
version of the workflow and task definition if you want to go that route.
