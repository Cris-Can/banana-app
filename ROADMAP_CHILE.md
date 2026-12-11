# Roadmap Cloud/DevOps para Chile — De 0 a Experto
## 2 horas/día · Ruta optimizada para empleabilidad + buen sueldo

---

## ⏱ Visión General del Plan

| Fase | Duración | Horas totales | Meta |
|------|----------|---------------|------|
| **0. Fundación** | 2 meses | ~120h | Operar Linux y red por ti mismo |
| **1. Scripting** | 2 meses | ~120h | Automatizar tareas con Python y Bash |
| **2. Cloud Core** | 4 meses | ~240h | Obtener AWS SAA + proyectos cloud |
| **3. DevOps** | 3 meses | ~180h | Docker + Terraform + CI/CD |
| **4. Profesional** | 3 meses | ~180h | Portafolio + certificaciones + empleo |
| **5. Especialista** | 4 meses | ~240h | Seguridad cloud + Kubernetes |
| **6. Arquitecto** | 6+ meses | ~360h | Multi-cloud + diseño de soluciones |
| **Total empleable (junior)** | **~7 meses** | **~420h** | **Cloud Engineer Junior** |
| **Total profesional sólido** | **~14 meses** | **~840h** | **Cloud/DevOps Engineer** |
| **Total experto** | **~24 meses** | **~1440h** | **Cloud Architect / Security** |

---

## NIVEL 0 — FUNDACIÓN (Meses 1-2)

### 🎯 Objetivo
Poder usar Linux como tu sistema principal, entender cómo se mueven los datos en internet, y manejar Git profesionalmente.

### 📅 Plan Semanal (2h/día = 14h/semana)

```
Mes 1 ─────────────────────────────────────────────────────
Semana 1-2: Linux fundamentals
Semana 3-4: Linux administration + Networking básico
Mes 2 ─────────────────────────────────────────────────────
Semana 5-6: Networking profundo + Git
Semana 7-8: Python fundamentals (empieza aquí)
```

#### SEMANA 1-2: Linux Fundamentals

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | ¿Qué es Linux? Instalación Ubuntu VM | [Linux Journey - Intro](https://linuxjourney.com/) | **Gratis** |
| 3-4 | Sistema de archivos, permisos, usuarios | [Ubuntu CLI Tutorial](https://ubuntu.com/tutorials/command-line-for-beginners) | **Gratis** |
| 5-6 | Comandos esenciales (ls, cd, grep, find, ps, top) | [FreeCodeCamp Linux Course](https://www.youtube.com/watch?v=ROjZy1Wb4IA) (4h) | **Gratis** |
| 7-8 | Vim/nano, pipes, redirección, variables de entorno | [Linux Journey - Text Fu](https://linuxjourney.com/lesson/vi-text-editor) | **Gratis** |
| 9-10 | Procesos, systemd, servicios | [NetworkChuck Linux Playlist](https://www.youtube.com/playlist?list=PLIhvC56v63IJIujb5cyEEDMzWh4LJ3K1f) | **Gratis** |
| 11-12 | Gestión de paquetes (apt, yum), repositorios | [DigitalOcean Linux Tutorials](https://www.digitalocean.com/community/tutorials) | **Gratis** |
| 13-14 | **Práctica intensiva**: monta un servidor web Apache/Nginx desde cero | — | — |

**Recursos extra Linux:**
- 📺 [NetworkChuck - Linux for Hackers](https://www.youtube.com/playlist?list=PLIhvC56v63IJIujb5cyEEDMzWh4LJ3K1f) — **Gratis**
- 📺 [FreeCodeCamp - Linux for Beginners](https://www.youtube.com/watch?v=ROjZy1Wb4IA) — **Gratis**
- 🌐 [Linux Journey](https://linuxjourney.com/) — **Gratis** (el mejor sitio para empezar)
- 🌐 [DigitalOcean Tutorials](https://www.digitalocean.com/community/tutorials) — **Gratis**
- 💰 [$12 Udemy - Linux Administration Bootcamp (Jason Cannon)](https://www.udemy.com/course/linux-administration-bootcamp/) — espera oferta
- 🆓 Alternativa gratis: [The Linux Foundation - Intro to Linux](https://www.edx.org/course/introduction-to-linux) — audit free

#### SEMANA 3-4: Linux Administration + Networking

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | SSH, scp, rsync, claves SSH | [DigitalOcean SSH Guide](https://www.digitalocean.com/community/tutorials/ssh-essentials-working-with-ssh-servers-clients-and-keys) | **Gratis** |
| 3-4 | Firewall (ufw, iptables), cron jobs | [Ubuntu Firewall Guide](https://ubuntu.com/server/docs/security-firewall) | **Gratis** |
| 5-6 | **REDES**: TCP/IP, direcciones IP, subnets, CIDR | [Professor Messer Network+](https://www.professormesser.com/network-plus/n10-008/) — videos 1-15 | **Gratis** |
| 7-8 | **REDES**: DNS, HTTP/HTTPS, puertos, protocolos | [Professor Messer Network+](https://www.professormesser.com/network-plus/n10-008/) — videos 16-30 | **Gratis** |
| 9-10 | **REDES**: Routing, Switching, NAT, DHCP | [PowerCert Animated Networking](https://www.youtube.com/c/PowerCert) | **Gratis** |
| 11-12 | Práctica: analiza tráfico con tcpdump, configura una red local | — | — |
| 13-14 | **🔥 Proyecto 1**: Servidor LAMP/LEMP completo en VM Linux | — | — |

**Recursos extra Networking:**
- 📺 [Professor Messer Network+ N10-008](https://www.professormesser.com/network-plus/n10-008/) — **GRATIS** (curso completo)
- 📺 [PowerCert - Animaciones de Networking](https://www.youtube.com/c/PowerCert) — **Gratis**
- 🌐 [Computer Networking Course - FreeCodeCamp](https://www.youtube.com/watch?v=qiQR5rTSshw) (9h) — **Gratis**
- 💰 [$15 Udemy - Network+ Prep](https://www.udemy.com/course/comptia-network-n10-008/) — espera oferta

#### SEMANA 5-6: Git + Repaso +

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | Git: init, add, commit, branch, merge | [Learn Git Branching](https://learngitbranching.js.org/) — **interactivo** | **Gratis** |
| 3-4 | Git: remote, push, pull, pull requests, forks | [GitHub Skills](https://skills.github.com/) | **Gratis** |
| 5-6 | GitHub: issues, actions básico, README, .gitignore | [GitHub Docs](https://docs.github.com/en/get-started) | **Gratis** |
| 7-8 | **🔥 Proyecto 2**: Crea tu GitHub con todos tus scripts de Linux | — | — |

**Recursos extra Git:**
- 🌐 [Learn Git Branching](https://learngitbranching.js.org/) — **GRATIS** (el mejor recurso interactivo)
- 🌐 [GitHub Skills](https://skills.github.com/) — **Gratis**
- 📺 [FreeCodeCamp Git Course](https://www.youtube.com/watch?v=RGOj5yH7evk) — **Gratis**

#### SEMANA 7-8: Python Fundamentals

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | Instalación, variables, tipos de datos, strings | [Python.org Tutorial](https://docs.python.org/3/tutorial/) | **Gratis** |
| 3-4 | Listas, diccionarios, tuplas, sets | [FreeCodeCamp Python](https://www.youtube.com/watch?v=rfscVS0vtbw) (4h) | **Gratis** |
| 5-6 | Condicionales, loops, funciones | [Automate the Boring Stuff](https://automatetheboringstuff.com/) — online gratis | **Gratis** |
| 7-8 | Archivos, excepciones, módulos | [Automate the Boring Stuff](https://automatetheboringstuff.com/) — capítulos 8-10 | **Gratis** |
| 9-10 | PIP, entornos virtuales, requests (HTTP calls) | [Real Python Tutorials](https://realpython.com/) | **Gratis** |
| 11-12 | **🔥 Proyecto 3**: Script que lea un CSV, procese datos y genere reporte | — | — |
| 13-14 | **🔥 Proyecto 4**: Script que haga backup automático + lo suba a GitHub | — | — |

**Recursos extra Python:**
- 🌐 [Automate the Boring Stuff with Python](https://automatetheboringstuff.com/) — **GRATIS** (libro online completo)
- 🌐 [Python.org Official Tutorial](https://docs.python.org/3/tutorial/) — **Gratis**
- 📺 [FreeCodeCamp Python Course](https://www.youtube.com/watch?v=rfscVS0vtbw) — **Gratis**
- 📺 [Real Python YouTube](https://www.youtube.com/c/realpython) — **Gratis**
- 💰 [$15 Udemy - 100 Days of Code (Angela Yu)](https://www.udemy.com/course/100-days-of-code/) — el MEJOR curso de Python
- 💰 [$15 Udemy - Complete Python Bootcamp (Jose Portilla)](https://www.udemy.com/course/complete-python-bootcamp/)

### ✅ Checklist Nivel 0
- [ ] Puedo instalar Linux, crear usuarios, manejar permisos
- [ ] Configuré un servidor web desde cero
- [ ] Sé explicar TCP/IP, DNS, HTTP, subnets
- [ ] Uso Git diariamente (add, commit, push, branch, merge)
- [ ] Escribo scripts básicos en Python
- [ ] Mi GitHub tiene mis proyectos subidos

---

## NIVEL 1 — SCRIPTING (Meses 2-4)

### 🎯 Objetivo
Automatizar tareas del sistema con Bash y Python, entender APIs REST, y manejar JSON/YAML como formato de datos.

### 📅 Plan Semanal

```
Mes 3 ─────────────────────────────────────────────────────
Semana 9-10: Python intermedio + APIs
Semana 11-12: Bash scripting + automatización
Mes 4 ─────────────────────────────────────────────────────
Semana 13-14: Proyectos de automatización
Semana 15-16: YAML, JSON, APIs REST en profundidad
```

#### SEMANA 9-10: Python Intermedio + APIs REST

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | Programación orientada a objetos básica | [Real Python OOP](https://realpython.com/python3-object-oriented-programming/) | **Gratis** |
| 3-4 | Módulos: os, sys, subprocess, shutil | [Python Docs - os module](https://docs.python.org/3/library/os.html) | **Gratis** |
| 5-6 | APIs REST: requests.get, post, JSON handling | [Real Python - requests](https://realpython.com/python-requests/) | **Gratis** |
| 7-8 | Consumir APIs públicas (GitHub API, OpenWeather, etc.) | [GitHub REST API Docs](https://docs.github.com/en/rest) | **Gratis** |
| 9-10 | JSON: leer, escribir, modificar desde Python | [Python JSON Docs](https://docs.python.org/3/library/json.html) | **Gratis** |
| 11-12 | **🔥 Proyecto 5**: Script que consulte una API, extraiga datos, los guarde en JSON | — | — |
| 13-14 | **🔥 Proyecto 6**: Script que automatice la creación de usuarios en Linux desde un CSV | — | — |

#### SEMANA 11-12: Bash Scripting Profesional

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | Shebang, variables, argumentos, exit codes | [FreeCodeCamp Bash](https://www.youtube.com/watch?v=SPwyp2NG-bE) | **Gratis** |
| 3-4 | Condicionales, loops, funciones en Bash | [DevOps Bash Tutorial](https://www.youtube.com/playlist?list=PLT98CRl2KxKGj-VKtApD8-zCqZP7hU7GJ) | **Gratis** |
| 5-6 | sed, awk, grep avanzado, expresiones regulares | [Learn Regex](https://regexone.com/) + [sed guide](https://www.grymoire.com/Unix/Sed.html) | **Gratis** |
| 7-8 | Automatización con cron, systemd timers | [DigitalOcean Cron Guide](https://www.digitalocean.com/community/tutorials/how-to-use-cron-to-automate-tasks-on-ubuntu) | **Gratis** |
| 9-10 | **🔥 Proyecto 7**: Script Bash que monitoree recursos del sistema y envíe alerta | — | — |
| 11-12 | **🔥 Proyecto 8**: Script de backup rotativo (diario/semanal/mensual) | — | — |

#### SEMANA 13-14: YAML + Proyectos Integradores

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | YAML: sintaxis, anidamiento, listas, diccionarios | [Learn YAML in 5 min](https://www.cloudbees.com/blog/yaml-tutorial-everything-you-need-get-started) | **Gratis** |
| 3-4 | YAML vs JSON vs TOML: cuándo usar cada uno | [YAML.org](https://yaml.org/) | **Gratis** |
| 5-6 | **🔥 Proyecto 9**: Script Python que lea config YAML y ejecute tareas | — | — |
| 7-8 | **🔥 Proyecto 10**: Pipeline Bash + Python que procese logs y genere reporte HTML | — | — |

#### SEMANA 15-16: APIs REST a Fondo

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | Métodos HTTP (GET, POST, PUT, DELETE), status codes | [MDN HTTP Guide](https://developer.mozilla.org/en-US/docs/Web/HTTP) | **Gratis** |
| 3-4 | Autenticación: API Keys, Basic Auth, OAuth básico | [FreeCodeCamp APIs Course](https://www.youtube.com/watch?v=GZvSYJDk-us) | **Gratis** |
| 5-6 | Postman / curl para probar APIs | [Postman Learning Center](https://learning.postman.com/) | **Gratis** |
| 7-8 | **🔥 Proyecto 11**: CRUD completo con API REST + Python + JSON | — | — |
| 9-10 | Práctica: automatizar tareas de GitHub via API | [GitHub API](https://docs.github.com/en/rest) | **Gratis** |
| 11-12 | **🔥 Proyecto 12**: Bot de Telegram/Webhook que alerte sobre eventos del sistema | — | — |
| 13-14 | **Repaso + evaluación**: Examen práctico de automatización | — | — |

### ✅ Checklist Nivel 1
- [ ] Escribo scripts Bash de más de 50 líneas
- [ ] Consumo APIs REST con Python y proceso JSON
- [ ] Leo y escribo archivos YAML
- [ ] Automatizo tareas con cron
- [ ] Tengo 5+ proyectos en mi GitHub

---

## NIVEL 2 — CLOUD CORE (Meses 4-8)

### 🎯 Objetivo
Obtener la certificación AWS Solutions Architect Associate (SAA-C03) y tener experiencia práctica real con los servicios core.

### 📅 Plan Semanal

```
Mes 5 ─────────────────────────────────────────────────────
Semana 17-20: AWS Fundamentals (IAM, EC2, S3, VPC)
Mes 6 ─────────────────────────────────────────────────────
Semana 21-24: AWS Services (RDS, Lambda, ECS, CloudWatch)
Mes 7 ─────────────────────────────────────────────────────
Semana 25-28: AWS SAA Exam Prep intensivo
Mes 8 ─────────────────────────────────────────────────────
Semana 29-32: Proyectos cloud + certificación
```

#### SEMANA 17-18: AWS IAM + EC2

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | Crear cuenta AWS Free Tier, explorar consola | [AWS Create Account](https://aws.amazon.com/free/) | **Gratis** |
| 3-4 | **IAM**: Users, Groups, Policies, Roles | [AWS IAM Docs](https://docs.aws.amazon.com/IAM/latest/UserGuide/) | **Gratis** |
| 5-6 | IAM Policies: efecto, acción, recurso, condition | [AWS Policy Generator](https://awspolicygen.s3.amazonaws.com/policygen.html) | **Gratis** |
| 7-8 | **EC2**: lanzar instancias, security groups, key pairs | [AWS EC2 Workshop](https://ec2spotworkshops.com/) | **Gratis** |
| 9-10 | EC2: user-data, AMIs, elastic IP, instance types | [AWS Skill Builder - EC2](https://explore.skillbuilder.aws/learn/course/185/amazon-ec2-fundamentals) | **Gratis** |
| 11-12 | **🔥 Proyecto 13**: Desplegar web app en EC2 con security groups | — | — |
| 13-14 | **🔥 Proyecto 14**: Crear IAM roles y políticas para separación de accesos | — | — |

**Recursos AWS:**
- 🌐 [AWS Skill Builder](https://explore.skillbuilder.aws/learn) — **GRATIS** (cursos oficiales)
- 🌐 [AWS Docs](https://docs.aws.amazon.com/) — **Gratis**
- 🌐 [AWS Workshops](https://workshops.aws/) — **Gratis** (laboratorios prácticos)
- 💰 [$15 Udemy - AWS Certified Cloud Practitioner (Stephane Maarek)](https://www.udemy.com/course/aws-certified-cloud-practitioner-new/)
- 💰 [$15 Udemy - AWS Certified SAA (Stephane Maarek)](https://www.udemy.com/course/aws-certified-solutions-architect-associate-saa-c03/) — EL MEJOR curso para SAA
- 💰 [$15 Udemy - AWS SAA Practice Exams (Tutorials Dojo)](https://www.udemy.com/course/aws-certified-solutions-architect-associate-amazon-practice-exams-saa-c03/)
- 📺 [FreeCodeCamp AWS Course](https://www.youtube.com/watch?v=3hLmDS179YE) — **Gratis**

#### SEMANA 19-20: S3 + VPC

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | **S3**: buckets, objetos, versioning, storage classes | [AWS S3 Workshop](https://s3.aws.amazon.com/workshops/) | **Gratis** |
| 3-4 | S3 policies, bucket policies, ACLs, encryption | [AWS S3 Security Docs](https://docs.aws.amazon.com/AmazonS3/latest/userguide/security.html) | **Gratis** |
| 5-6 | **VPC**: subnets, route tables, internet gateway, NAT | [AWS VPC Docs](https://docs.aws.amazon.com/vpc/latest/userguide/) | **Gratis** |
| 7-8 | VPC: security groups vs NACLs, VPC peering, endpoints | [AWS VPC Workshop](https://www.vpcworkshop.com/) | **Gratis** |
| 9-10 | **🔥 Proyecto 15**: Static website hosting en S3 + CloudFront | — | — |
| 11-12 | **🔥 Proyecto 16**: VPC con subnets públicas/privadas + NAT + bastion host | — | — |

#### SEMANA 21-22: RDS + Lambda

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | **RDS**: lanzar DB, configurar, security groups, backups | [AWS RDS Workshop](https://www.rds-workshop.com/) | **Gratis** |
| 3-4 | RDS: read replicas, multi-AZ, snapshots | [AWS RDS Docs](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/) | **Gratis** |
| 5-6 | **Lambda**: crear funciones, triggers, permisos | [AWS Lambda Workshop](https://www.lambdaandfriends.com/) | **Gratis** |
| 7-8 | Lambda + S3 + SNS/SQS: arquitecturas serverless | [AWS Serverless Workshop](https://serverlessland.com/) | **Gratis** |
| 9-10 | **🔥 Proyecto 17**: API serverless con Lambda + API Gateway | — | — |
| 11-12 | **🔥 Proyecto 18**: Web app con EC2, RDS, S3 para media | — | — |

#### SEMANA 23-24: Monitoreo + Contenedores en AWS

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | **CloudWatch**: métricas, logs, alarms, dashboards | [AWS CloudWatch Docs](https://docs.aws.amazon.com/AmazonCloudWatch/latest/monitoring/) | **Gratis** |
| 3-4 | CloudTrail: logging de API calls, audit trail | [AWS CloudTrail Docs](https://docs.aws.amazon.com/awscloudtrail/latest/userguide/) | **Gratis** |
| 5-6 | **ECS**: clusters, tasks, services, Fargate | [AWS ECS Workshop](https://ecsworkshop.com/) | **Gratis** |
| 7-8 | ECR: repositorio de imágenes Docker | [AWS ECR Docs](https://docs.aws.amazon.com/AmazonECR/latest/userguide/) | **Gratis** |
| 9-10 | **🔥 Proyecto 19**: Aplicación contenerizada en ECS Fargate | — | — |
| 11-12 | **🔥 Proyecto 20**: Dashboard CloudWatch con métricas de instancias | — | — |

#### SEMANA 25-28: AWS SAA Certification Prep (intensivo)

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-4 | Well-Architected Framework (5 pilares) | [AWS WA Framework](https://docs.aws.amazon.com/wellarchitected/latest/framework/) | **Gratis** |
| 5-8 | EC2 + Auto Scaling + ELB a fondo | [$15 Udemy - Stephane Maarek SAA Course](https://www.udemy.com/course/aws-certified-solutions-architect-associate-saa-c03/) | 💰 |
| 9-12 | S3 + RDS + DynamoDB + ElastiCache | Mismo curso | 💰 |
| 13-16 | VPC + Route53 + CloudFront + AWS WAF | Mismo curso | 💰 |
| 17-20 | Serverless (Lambda, API GW, Step Functions) | Mismo curso | 💰 |
| 21-24 | Security (KMS, Secrets Manager, IAM advanced) | Mismo curso | 💰 |
| 25-28 | **Exámenes de práctica** | [$15 Udemy - Tutorials Dojo Practice Exams](https://www.udemy.com/course/aws-certified-solutions-architect-associate-amazon-practice-exams-saa-c03/) | 💰 |

**⚠️ Hacer el examen SAA-C03**: $150 USD. Cuando saques ~80% en 3 practice exams seguidos, programa el real.

#### SEMANA 29-32: Proyectos Cloud Reales

| Proyecto | Descripción | Dificultad |
|----------|-------------|------------|
| **21** | Migrar app on-premise a AWS (lift & shift) | Media |
| **22** | Arquitectura multi-tier con VPC, ALB, EC2, RDS | Media |
| **23** | Website serverless con S3 + CloudFront + Lambda@Edge | Media |
| **24** | Pipeline de datos con S3 + Lambda + DynamoDB | Media-Alta |
| **25** | Infraestructura como código con AWS CDK (Python) | Media |

### ✅ Checklist Nivel 2
- [ ] Certificación AWS SAA obtenida
- [ ] He desplegado 5+ arquitecturas en AWS
- [ ] Entiendo IAM a fondo (policies, roles, SCP)
- [ ] Creé una VPC personalizada con subnets pública/privada
- [ ] Tengo proyectos serverless funcionando

---

## NIVEL 3 — DEVOPS (Meses 8-11)

### 🎯 Objetivo
Dominar Docker, Terraform y CI/CD para automatizar completamente el ciclo de vida del software.

### 📅 Plan Semanal

```
Mes 9 ─────────────────────────────────────────────────────
Semana 33-36: Docker profundo
Mes 10 ────────────────────────────────────────────────────
Semana 37-40: Terraform
Mes 11 ────────────────────────────────────────────────────
Semana 41-44: CI/CD (GitHub Actions + GitLab CI)
Semana 45-48: Proyectos integradores DevOps
```

#### SEMANA 33-36: Docker (Profundo)

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-3 | Docker: imágenes, contenedores, Dockerfile, docker-compose | [Docker Official Docs](https://docs.docker.com/get-started/) | **Gratis** |
| 4-6 | Dockerfile: FROM, RUN, CMD, ENTRYPOINT, COPY, multi-stage | [Docker Best Practices](https://docs.docker.com/develop/dev-best-practices/) | **Gratis** |
| 7-9 | Docker Compose: servicios, redes, volúmenes | [Docker Compose Docs](https://docs.docker.com/compose/) | **Gratis** |
| 10-12 | Docker networking, volúmenes, bind mounts | [Docker Networking](https://docs.docker.com/network/) | **Gratis** |
| 13-15 | Docker Hub, ECR, tags, versionado | [Docker Hub](https://hub.docker.com/) | **Gratis** |
| 16-18 | **🔥 Proyecto 26**: Dockerizar app web + DB con docker-compose | — | — |
| 19-21 | **🔥 Proyecto 27**: Multi-stage build para optimizar imágenes | — | — |

**Recursos Docker:**
- 🌐 [Docker Docs](https://docs.docker.com/) — **Gratis**
- 🌐 [Docker Curriculum](https://docker-curriculum.com/) — **Gratis**
- 📺 [TechWorldWithNana - Docker Course](https://www.youtube.com/watch?v=3c-iBn73dDE) — **Gratis** (excelente)
- 📺 [FreeCodeCamp Docker](https://www.youtube.com/watch?v=Gjnup-PuquQ) — **Gratis**
- 💰 [$15 Udemy - Docker Mastery (Bret Fisher)](https://www.udemy.com/course/docker-mastery/) — el mejor curso pago

#### SEMANA 37-40: Terraform

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | IaC concepts, Terraform vs CloudFormation vs Pulumi | [HashiCorp Learn](https://developer.hashicorp.com/terraform/tutorials) | **Gratis** |
| 3-4 | HCL syntax, resources, variables, outputs | [Terraform Intro](https://developer.hashicorp.com/terraform/tutorials/aws/aws-build) | **Gratis** |
| 5-6 | Terraform state, remote state (S3 + DynamoDB) | [Terraform State Docs](https://developer.hashicorp.com/terraform/language/state) | **Gratis** |
| 7-8 | Modules: crear y reutilizar módulos | [Terraform Modules](https://developer.hashicorp.com/terraform/language/modules) | **Gratis** |
| 9-10 | Terraform workspaces, data sources | [Terraform Workspaces](https://developer.hashicorp.com/terraform/language/state/workspaces) | **Gratis** |
| 11-12 | **🔥 Proyecto 28**: Desplegar VPC + EC2 + RDS con Terraform | — | — |
| 13-14 | **🔥 Proyecto 29**: Crear módulo reutilizable de VPC | — | — |
| 15-16 | **🔥 Proyecto 30**: Infraestructura completa de 3-tier app con Terraform | — | — |

**Recursos Terraform:**
- 🌐 [HashiCorp Learn - Terraform](https://developer.hashicorp.com/terraform/tutorials) — **GRATIS** (oficial y excelente)
- 📺 [TechWorldWithNana - Terraform Course](https://www.youtube.com/watch?v=SLB_c_ayRMo) — **Gratis**
- 📺 [FreeCodeCamp Terraform](https://www.youtube.com/watch?v=l5k1ai_GBDE) — **Gratis**
- 💰 [$15 Udemy - Terraform Associate (Bryan Krausen)](https://www.udemy.com/course/terraform-associate-2023/)
- 💰 [$15 Udemy - Terraform for AWS (Zeal Vora)](https://www.udemy.com/course/terraform-for-aws/)

#### SEMANA 41-44: CI/CD

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-2 | Conceptos CI/CD: build, test, deploy, stages | [GitHub Actions Docs](https://docs.github.com/en/actions) | **Gratis** |
| 3-4 | GitHub Actions: workflows, jobs, steps, runners | [GitHub Actions Quickstart](https://docs.github.com/en/actions/quickstart) | **Gratis** |
| 5-6 | Actions: triggers, matrix builds, artifacts, secrets | [GitHub Actions Workflow Syntax](https://docs.github.com/en/actions/using-workflows/workflow-syntax-for-github-actions) | **Gratis** |
| 7-8 | **🔥 Proyecto 31**: CI/CD pipeline que build + test + deploy a AWS | — | — |
| 9-10 | GitLab CI: .gitlab-ci.yml, runners, stages | [GitLab CI Docs](https://docs.gitlab.com/ee/ci/) | **Gratis** |
| 11-12 | **🔥 Proyecto 32**: Pipeline GitLab CI para app contenerizada | — | — |
| 13-14 | **🔥 Proyecto 33**: CI/CD completo: GitHub → Actions → Build → ECR → ECS | — | — |

**Recursos CI/CD:**
- 🌐 [GitHub Actions Docs](https://docs.github.com/en/actions) — **Gratis**
- 🌐 [GitLab CI Docs](https://docs.gitlab.com/ee/ci/) — **Gratis**
- 📺 [TechWorldWithNana - GitHub Actions](https://www.youtube.com/watch?v=R8_veQiYBjI) — **Gratis**
- 📺 [FreeCodeCamp CI/CD](https://www.youtube.com/watch?v=TLB5MY9BBa4) — **Gratis**

#### SEMANA 45-48: Proyectos DevOps Integradores

| Proyecto | Descripción | Dificultad |
|----------|-------------|------------|
| **34** | CI/CD + Terraform: pipeline que plan/apply infraestructura | Alta |
| **35** | GitOps: infraestructura declarativa con Terraform Cloud | Media-Alta |
| **36** | Docker + AWS ECS + CI/CD: deploy automático contenerizado | Alta |
| **37** | Monitoreo: CloudWatch + SNS + Lambda para auto-remediación | Alta |

### ✅ Checklist Nivel 3
- [ ] Escribo Dockerfile multi-stage sin mirar docs
- [ ] Terraform: despliego infraestructura completa con módulos
- [ ] Tengo pipelines CI/CD funcionando con GitHub Actions
- [ ] Certificación Terraform Associate (opcional, ~$70 USD)
- [ ] Puedo desplegar una app completa desde cero con IaC + CI/CD

---

## NIVEL 4 — PROFESIONAL (Meses 11-14)

### 🎯 Objetivo
Construir portafolio sólido, certificaciones clave, perfilar CV para empleos cloud/DevOps en Chile.

### 📅 Plan Semanal

```
Mes 12 ────────────────────────────────────────────────────
Semana 49-52: Kubernetes fundamentals
Mes 13 ────────────────────────────────────────────────────
Semana 53-56: Proyectos portafolio + CV + LinkedIn
Mes 14 ────────────────────────────────────────────────────
Semana 57-60: Certificaciones + postulación a empleos
```

#### SEMANA 49-52: Kubernetes Fundamentals

| Día | Tema | Recurso | Tipo |
|-----|------|---------|------|
| 1-4 | K8s: pods, deployments, services, namespaces | [Kubernetes Official Docs](https://kubernetes.io/docs/tutorials/) | **Gratis** |
| 5-8 | kubectl, configmaps, secrets, volumes | [K8s Basics Tutorial](https://kubernetes.io/docs/tutorials/kubernetes-basics/) | **Gratis** |
| 9-12 | **🔥 Proyecto 38**: Desplegar app en minikube/k3s local | — | — |
| 13-16 | **🔥 Proyecto 39**: Deploy en EKS con Terraform | — | — |

**Recursos K8s:**
- 🌐 [Kubernetes Docs Tutorials](https://kubernetes.io/docs/tutorials/) — **Gratis**
- 📺 [TechWorldWithNana - K8s Course](https://www.youtube.com/watch?v=X48VuDVv0do) — **Gratis**
- 💰 [$15 Udemy - Certified Kubernetes Administrator (CKA)](https://www.udemy.com/course/certified-kubernetes-administrator/) — si certificas

#### SEMANA 53-56: Portafolio + LinkedIn + CV

| Tema | Acción | Recurso |
|------|--------|---------|
| GitHub profesional | READMEs detallados, shields, proyectos pinneados | [GitHub Profile Guide](https://docs.github.com/en/account-and-profile/setting-up-and-managing-your-github-profile) |
| LinkedIn técnico | Headline, about, skills, certifications, proyectos | [LinkedIn Profile Optimization](https://www.linkedin.com/help/linkedin/topics/profile) |
| CV para Chile | Formato ATS, palabras clave Cloud/DevOps | [Canva templates](https://www.canva.com/resumes/templates/) |
| Blog técnico | 3 artículos en Medium/dev.to sobre tus proyectos | [dev.to](https://dev.to/) |

#### SEMANA 57-60: Certificaciones + Empleo

**Certificaciones clave para el mercado chileno (prioridad):**

| Certificación | Tiempo estudio | Costo | Valor en Chile |
|---------------|----------------|-------|----------------|
| **AWS SAA** (ya obtenida) | 6-8 semanas | $150 USD | **Máximo** |
| **Terraform Associate** | 2-3 semanas | $70 USD | Alto |
| **AWS Security Specialty** | 4-6 semanas | $150 USD | Alto |
| **CKA** (Kubernetes) | 6-8 semanas | $395 USD | Alto |

**Dónde buscar empleo en Chile:**
- [GetOnBoard](https://www.getonbrd.com/) — startups tech Chile
- [Laborum](https://www.laborum.cl/) — portal general
- [Trabajando.cl](https://www.trabajando.cl/) — portal general
- [LinkedIn Jobs](https://www.linkedin.com/jobs/) — filtrar Chile
- [Chiletrabajos](https://www.chiletrabajos.cl/) — portal general
- [IT Hunter](https://www.it-hunter.cl/) — headhunter TI especializado
- [IT Workers](https://www.itworkers.cl/) — headhunter cloud/devops

### ✅ Checklist Nivel 4
- [ ] LinkedIn optimizado con skills cloud + DevOps
- [ ] CV listo con proyectos y certificaciones
- [ ] GitHub con 5+ proyectos documentados
- [ ] Postulando activamente a Cloud Engineer Junior / DevOps Trainee
- [ ] Networking activo en comunidades tech Chile

---

## NIVEL 5 — ESPECIALISTA (Meses 14-18)

### 🎯 Objetivo
Especializarte en Cloud Security + AWS Security para saltar a $2.5M-$4.5M CLP.

### Temas clave:

| Tema | Recurso | Tipo |
|------|---------|------|
| **AWS Security Hub + GuardDuty** | [AWS Security Workshop](https://catalog.workshops.aws/security) | **Gratis** |
| **AWS KMS + Secrets Manager** | [AWS KMS Docs](https://docs.aws.amazon.com/kms/latest/developerguide/) | **Gratis** |
| **AWS WAF + Shield** | [AWS WAF Workshop](https://www.wafworkshop.com/) | **Gratis** |
| **IAM avanzado + SCP** | [AWS IAM Workshop](https://iamworkshops.com/) | **Gratis** |
| **Security+ certification** | [Professor Messer Security+](https://www.professormesser.com/security-plus/sy0-601/) | **Gratis** |
| **CISSP (prep)** | [CISSP Study Guide](https://www.isc2.org/Membership/Study) | 💰 |

### Proyectos nivel especialista:

| Proyecto | Descripción | Dificultad |
|----------|-------------|------------|
| **40** | Security Baseline: IAM, SCP, CloudTrail, GuardDuty, Security Hub | Alta |
| **41** | Serverless API con autenticación Cognito + WAF | Alta |
| **42** | KMS encryption para datos en reposo y tránsito | Alta |
| **43** | Pipeline de seguridad automatizada (Inspector + Lambda + remediación) | Muy Alta |
| **44** | Cumplimiento: AWS Config Rules + custom con Lambda | Alta |

---

## NIVEL 6 — ARQUITECTO (Meses 18-24+)

### 🎯 Objetivo
Diseñar arquitecturas cloud completas, multi-región, alta disponibilidad, y seguridad zero-trust. Sueldo target: $4.5M-$9M+ CLP.

### Temas clave:

| Tema | Recurso | Tipo |
|------|---------|------|
| **AWS Well-Architected** | [WA Lens](https://docs.aws.amazon.com/wellarchitected/latest/userguide/) | **Gratis** |
| **AWS Organizations + SCP** | [AWS Org Docs](https://docs.aws.amazon.com/organizations/latest/userguide/) | **Gratis** |
| **Multi-account strategy** | [AWS Multi-account Best Practices](https://docs.aws.amazon.com/whitepapers/latest/organizing-your-aws-environment/) | **Gratis** |
| **Disaster Recovery + Backup** | [AWS DR Whitepaper](https://docs.aws.amazon.com/whitepapers/latest/disaster-recovery-workloads-on-aws/) | **Gratis** |
| **FinOps + cost optimization** | [AWS Cost Management](https://docs.aws.amazon.com/cost-management/) | **Gratis** |
| **Kubernetes avanzado** | [K8s Production Best Practices](https://www.youtube.com/watch?v=6LJDNf1tVnU) | **Gratis** |
| **CISSP** (certificación) | 3-6 meses estudio, $749 USD | 💰 |

### Proyectos nivel arquitecto:

| Proyecto | Descripción | Dificultad |
|----------|-------------|------------|
| **45** | Arquitectura multi-AZ + multi-región con failover automático | Muy Alta |
| **46** | Landing Zone AWS: multi-account con SCP, SSO, GuardDuty centralizado | Muy Alta |
| **47** | EKS Production-grade: Fargate, Auto Scaling, HPA, VPA | Muy Alta |
| **48** | Zero Trust Architecture en AWS con IAM, VPC endpoints, PrivateLink | Muy Alta |
| **49** | Migración completa on-premise → AWS con 7 Rs strategy | Muy Alta |
| **50** | SOC en AWS: Security Hub + GuardDuty + Detective + Lambda auto-remediation | Experto |

---

## 📚 RESUMEN DE RECURSOS POR TIPO

### 🆓 Recursos 100% Gratis (los mejores)

| Tema | Recurso | URL |
|------|---------|-----|
| Linux | Linux Journey | https://linuxjourney.com/ |
| Linux | DigitalOcean Tutorials | https://www.digitalocean.com/community/tutorials |
| Python | Automate the Boring Stuff | https://automatetheboringstuff.com/ |
| Networking | Professor Messer Network+ | https://www.professormesser.com/network-plus/n10-008/ |
| Git | Learn Git Branching (interactivo) | https://learngitbranching.js.org/ |
| Docker | Docker Docs | https://docs.docker.com/get-started/ |
| Terraform | HashiCorp Learn | https://developer.hashicorp.com/terraform/tutorials |
| AWS | AWS Skill Builder | https://explore.skillbuilder.aws/learn |
| AWS | AWS Workshops | https://workshops.aws/ |
| K8s | Kubernetes Docs Tutorials | https://kubernetes.io/docs/tutorials/ |
| CI/CD | GitHub Actions Docs | https://docs.github.com/en/actions |
| Seguridad | Professor Messer Security+ | https://www.professormesser.com/security-plus/sy0-601/ |

### 📺 Canales YouTube Esenciales

| Canal | Por qué | Link |
|-------|---------|------|
| **TechWorldWithNana** | Mejores cursos gratuitos de Docker, K8s, Terraform, CI/CD | https://www.youtube.com/c/TechWorldWithNana |
| **NetworkChuck** | Linux, redes, hacking explicado para principiantes | https://www.youtube.com/c/NetworkChuck |
| **FreeCodeCamp** | Cursos completos de todo (8-10h cada uno) | https://www.youtube.com/c/Freecodecamp |
| **Professor Messer** | Networking y seguridad (curso completo GRATIS) | https://www.youtube.com/c/ProfessorMesser |
| **PowerCert** | Animaciones de networking visuales | https://www.youtube.com/c/PowerCert |
| **AWS Official** | Lo último de AWS directo de la fuente | https://www.youtube.com/c/AmazonWebServices |
| **Real Python** | Python avanzado y práctico | https://www.youtube.com/c/realpython |

### 💰 Cursos de Pago que VALEN LA PENA (esperar ofertas $10-15 USD)

| Curso | Instructor | Precio normal | Precio oferta |
|-------|-----------|---------------|---------------|
| AWS Certified SAA | Stephane Maarek | $84.99 | ~$14.99 |
| AWS Practice Exams | Tutorials Dojo | $84.99 | ~$14.99 |
| Docker Mastery | Bret Fisher | $84.99 | ~$14.99 |
| Terraform Associate | Bryan Krausen | $84.99 | ~$14.99 |
| 100 Days of Code (Python) | Angela Yu | $84.99 | ~$14.99 |
| Linux Admin Bootcamp | Jason Cannon | $84.99 | ~$14.99 |
| CKA Course | Mumshad Mannambeth | $84.99 | ~$14.99 |
| Ultimate AWS Security | Zeal Vora | $84.99 | ~$14.99 |

**💡 Tip:** Todos los cursos de Udemy están en oferta por $9.99-$15.99 CADA SEMANA. NUNCA pagues precio completo.

---

## 🏆 RUTA DE CERTIFICACIONES PARA CHILE

```mermaid
flowchart TD
    A[Cloud Practitioner] --> B[AWS SAA]
    B --> C[AWS Security Specialty]
    B --> D[Terraform Associate]
    A --> E[Security+]
    E --> F[CISSP]
    D --> G[CKA]
    G --> H[CKS]
    C --> I[AWS Solutions Architect Professional]
    F --> I
    I --> J[AWS Security - Advanced]
```

### Orden recomendado + costos

| # | Certificación | Tiempo | Costo USD | Sueldo target CLP |
|---|---------------|--------|-----------|-------------------|
| 1 | **AWS Cloud Practitioner** | 2 semanas | $100 | $1.3M-$1.9M |
| 2 | **AWS SAA** | 6-8 semanas | $150 | $1.9M-$3.3M |
| 3 | **Terraform Associate** | 2-3 semanas | $70 | $2.5M-$4.2M |
| 4 | **AWS Security Specialty** | 4-6 semanas | $150 | $3.5M-$5.0M |
| 5 | **CKA** | 6-8 semanas | $395 | $3.5M-$5.5M |
| 6 | **CISSP** | 3-6 meses | $749 | $5.0M-$10M+ |

---

## 📊 KPIs DE PROGRESO

| Mes | Meta | Indicador |
|-----|------|-----------|
| Mes 2 | Nivel 0 completo | 10 proyectos en GitHub |
| Mes 4 | Nivel 1 completo | 15+ scripts, 5 proyectos Python |
| Mes 8 | AWS SAA obtenida | Certificado + 25 proyectos cloud |
| Mes 11 | Nivel 3 completo | Pipeline CI/CD funcionando, infraestructura Terraform |
| Mes 14 | Primer empleo cloud | Postulaciones activas, entrevistas técnicas |
| Mes 18 | Nivel 5 especialista | Proyectos de seguridad cloud |
| Mes 24 | Arquitecto cloud | Arquitecturas multi-región, mentoría |

---

## 🎯 RESUMEN: En 7 meses puedes estar empleable

```
Mes 1-2:  Linux + Redes + Git + Python básico
Mes 3-4:  Python avanzado + Bash + APIs + YAML/JSON
Mes 5-6:  AWS Core + primeros proyectos cloud
Mes 7:    AWS SAA Certification + proyectos finales
          ────────────────────────────────────────
          ✅ LISTO PARA POSTULAR A CLOUD JUNIOR
          Sueldo target: $1.3M - $2.5M CLP
```

**El mercado chileno necesita desesperadamente cloud engineers.** Hay más de 5,000 posiciones abiertas sin cubrir. Si llegas a AWS SAA + Terraform + Docker + proyectos reales en GitHub, **tienes empleo seguro en Chile.**

---

## 🌐 Comunidades Tech en Chile (networking)

- [AWS User Group Santiago](https://www.meetup.com/AWS-Santiago/) — Meetups mensuales
- [DevOps Chile](https://www.meetup.com/DevOpsChile/) — Comunidad DevOps
- [Ciberseguridad Chile](https://www.linkedin.com/groups/3951102/) — Grupo LinkedIn
- [Python Chile](https://www.meetup.com/python-chile/) — Comunidad Python
- [Linux User Group Chile](https://www.lugchile.cl/) — Comunidad Linux

---

**¿Quieres que desarrolle ALGÚN nivel en específico con más detalle (día por día)?** Por ejemplo, puedo expandir las semanas 17-28 de AWS con ejercicios específicos de la Free Tier.
