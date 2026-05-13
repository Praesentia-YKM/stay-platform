# 🏨 stay-platform

> 숙박(Stay) 도메인을 위한 Spring Boot 3.4 + Java 21 멀티모듈 백엔드.
> API · Batch · Streamer를 단일 코드베이스에서 운영합니다.

![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.4-6DB33F?logo=springboot&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-Kotlin%20DSL-02303A?logo=gradle&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7.0-DC382D?logo=redis&logoColor=white)
![Kafka](https://img.shields.io/badge/Kafka-3.5-231F20?logo=apachekafka&logoColor=white)
![License](https://img.shields.io/github/license/Praesentia-YKM/stay-platform)
![Last Commit](https://img.shields.io/github/last-commit/Praesentia-YKM/stay-platform)

---

## Table of Contents

- [Overview](#overview)
- [Tech Stack](#tech-stack)
- [Requirements](#requirements)
- [Quick Start](#quick-start)
- [Multi-Module Structure](#multi-module-structure)
- [Package Layout (Layered Architecture)](#package-layout-layered-architecture)
- [Application Profiles](#application-profiles)
- [Build & Run](#build--run)
- [Testing](#testing)
- [API Documentation](#api-documentation)
- [Monitoring](#monitoring)
- [Infrastructure Ports](#infrastructure-ports)
- [Project Conventions](#project-conventions)

---

## Overview

`stay-platform`은 숙박 도메인(객실/예약/요금/투숙)을 다루기 위한 백엔드 기반 프로젝트입니다.
실행 단위인 `apps/*`, 재사용 가능한 인프라 설정인 `modules/*`, 부가 기능 add-on인 `supports/*` 로 책임을 분리합니다.

| 앱 | 역할 | Web Type |
|---|---|---|
| `stay-api` | REST API 서버 (사용자/관리자 API 진입점) | servlet (Tomcat) |
| `stay-batch` | Spring Batch 기반 정기/임시 잡 (정산·집계·정리) | none |
| `stay-streamer` | Kafka consumer/producer 기반 이벤트 처리 | servlet (Tomcat) |

---

## Tech Stack

| Category | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.4.4, Spring Cloud 2024.0.1 |
| Persistence | Spring Data JPA (Hibernate), QueryDSL (Jakarta) |
| Database | MySQL 8.0 |
| Cache | Redis 7.0 (master + readonly replica) |
| Messaging | Apache Kafka 3.5 (KRaft mode) |
| Build | Gradle (Kotlin DSL) |
| Test | JUnit 5, Testcontainers, Mockito, springmockk, Instancio |
| Observability | Spring Actuator + Prometheus + Grafana |
| API Doc | springdoc-openapi (Swagger UI) |
| Code Quality | ktlint, CodeRabbit (PR 리뷰 자동화), JaCoCo |

---

## Requirements

- **JDK 21** (Gradle toolchain이 자동 다운로드하지만 시스템에 설치돼 있으면 더 빠릅니다)
- **Docker Desktop** (또는 Docker Engine + Compose v2)
- (선택) IntelliJ IDEA 2024.x 이상 — `.http` 파일과 Gradle Kotlin DSL 지원

---

## Quick Start

```shell
# 1) 인프라 기동 (MySQL, Redis master/replica, Kafka, kafka-ui)
docker-compose -f ./docker/infra-compose.yml up -d

# 2) 모니터링 스택 기동 (선택)
docker-compose -f ./docker/monitoring-compose.yml up -d

# 3) API 서버 실행
./gradlew :apps:stay-api:bootRun

# 4) 접속 확인
#   - Swagger UI : http://localhost:8080/swagger-ui.html
#   - Actuator   : http://localhost:8081/actuator/health
#   - Grafana    : http://localhost:3000  (admin / admin)
#   - kafka-ui   : http://localhost:9099
```

---

## Multi-Module Structure

```
Root
├── apps ( spring-applications )       # 실행 가능한 SpringBootApplication
│   ├── 📦 stay-api                    # REST API 서버
│   ├── 📦 stay-batch                  # Spring Batch
│   └── 📦 stay-streamer               # Kafka 이벤트 처리
├── modules ( reusable-configurations )# 도메인 비의존 설정
│   ├── 📦 jpa                         # DataSource + JPA + QueryDSL + BaseEntity
│   ├── 📦 redis                       # Lettuce master/replica 설정
│   └── 📦 kafka                       # Producer/Consumer 공통 설정
└── supports ( add-ons )               # 부가 기능
    ├── 📦 jackson                     # ObjectMapper 커스터마이즈
    ├── 📦 monitoring                  # Actuator + Micrometer + Prometheus
    └── 📦 logging                     # Logback (콘솔/JSON/Slack appender)
```

**의존 규칙:**
- `apps/*` → `modules/*`, `supports/*` 의존 허용
- `modules/*`, `supports/*` 은 서로/도메인을 알지 못함
- 같은 레이어끼리는 상호 참조 금지

각 `app`은 자기에게 필요한 모듈만 `build.gradle.kts`에서 선택적으로 의존합니다. 예: `stay-api`는 `jpa + redis + jackson + logging + monitoring`만 의존하고, `stay-streamer`는 추가로 `kafka`를 의존합니다.

---

## Package Layout (Layered Architecture)

각 `app` 내부는 다음 레이어 규칙을 따릅니다.

```
com.stay
├── interfaces       # 외부 진입점 — Controller, Kafka Consumer, etc.
│   └── api
│       └── {domain}
├── application      # 유스케이스 조합 — Facade, DTO 변환
│   └── {domain}
├── domain           # 핵심 비즈니스 — Entity (Model), Repository (interface), Service
│   └── {domain}
├── infrastructure   # 외부 시스템 어댑터 — RepositoryImpl, JpaRepository
│   └── {domain}
└── support          # 횡단 관심사 — error, util
```

**호출 방향:** `interfaces → application → domain ← infrastructure`
- `domain.Repository` 는 인터페이스, `infrastructure.RepositoryImpl` 가 구현 (의존성 역전)
- `application.Facade` 는 여러 `domain.Service` 를 조합하는 유스케이스 단위
- `interfaces.Controller` 는 얇은 진입점, 비즈니스 로직 금지

샘플 도메인으로 `example` 패키지가 포함되어 있으니, 새 도메인 추가 시 동일한 구조를 따르면 됩니다.

---

## Application Profiles

`local` (기본) / `test` / `dev` / `qa` / `prd` 의 5개 프로파일을 지원합니다.

| Profile | 용도 | DB | 특이사항 |
|---|---|---|---|
| `local` | 개발자 로컬 | docker MySQL | `ddl-auto: create`, Swagger 활성화 |
| `test` | 테스트 | Testcontainers MySQL | `ddl-auto: create`, 격리 컨테이너 |
| `dev` | 개발 서버 | dev DB | Swagger 활성화 |
| `qa` | QA 환경 | qa DB | Swagger 비활성화 |
| `prd` | 운영 | prod DB | Swagger 비활성화, slack 알림 활성화 |

프로파일은 `--spring.profiles.active=qa` 또는 `SPRING_PROFILES_ACTIVE=qa` 환경변수로 전환합니다.

---

## Build & Run

### 전체 빌드 (테스트 포함)
```shell
./gradlew build
```

### 특정 앱만 빌드
```shell
./gradlew :apps:stay-api:build
./gradlew :apps:stay-batch:build
./gradlew :apps:stay-streamer:build
```

### 개발 실행 (bootRun)
```shell
./gradlew :apps:stay-api:bootRun
./gradlew :apps:stay-streamer:bootRun
```

### 배치 잡 실행
```shell
./gradlew :apps:stay-batch:bootRun --args="--job.name=demoJob"
```

### Jar 빌드 후 실행
```shell
./gradlew :apps:stay-api:bootJar
java -jar apps/stay-api/build/libs/stay-api-*.jar
```

---

## Testing

```shell
# 전체 테스트
./gradlew test

# 특정 모듈만
./gradlew :apps:stay-api:test

# 커버리지 리포트 생성 (JaCoCo XML)
./gradlew test jacocoTestReport
```

- 통합/E2E 테스트는 **Testcontainers** 로 실제 MySQL/Redis 인스턴스를 띄워서 검증합니다. Docker 데몬이 실행 중이어야 합니다.
- `modules/jpa` 와 `modules/redis` 는 `testFixtures` 를 제공해 다른 모듈의 테스트가 재사용합니다.
- 모든 테스트는 `Asia/Seoul` 타임존, `spring.profiles.active=test` 로 실행됩니다 (`build.gradle.kts` 참조).

---

## API Documentation

`local` / `dev` 프로파일에서 Swagger UI가 활성화됩니다.

- Swagger UI : `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON : `http://localhost:8080/v3/api-docs`

샘플 HTTP 요청은 `http/stay-api/*.http` 에 있고, IntelliJ HTTP Client에서 바로 실행 가능합니다. 환경 변수는 `http/http-client.env.json` 에 정의되어 있습니다.

---

## Monitoring

`supports/monitoring` 모듈이 Spring Actuator + Micrometer + Prometheus 익스포터를 통합 설정합니다.

| 항목 | 위치 |
|---|---|
| Actuator base | `http://localhost:8081/actuator` |
| Health probe | `/actuator/health` (`liveness`, `readiness` 그룹) |
| Prometheus scrape | `/actuator/prometheus` |
| Grafana 대시보드 | `http://localhost:3000` (admin / admin) |
| Prometheus UI | `http://localhost:9090` |

Grafana 데이터소스(Prometheus)는 `docker/grafana/provisioning/datasources/` 가 자동 프로비저닝합니다.

---

## Infrastructure Ports

`docker/infra-compose.yml` 로 기동되는 컨테이너 포트:

| Service | Container Port | Host Port | 용도 |
|---|---|---|---|
| MySQL | 3306 | 3306 | DB (스키마: `stay`) |
| Redis master | 6379 | 6379 | 쓰기/읽기 |
| Redis readonly | 6379 | 6380 | 읽기 전용 replica |
| Kafka broker | 9092 | 9092 | 인-네트워크 |
| Kafka host listener | 19092 | 19092 | 호스트에서 접근 |
| kafka-ui | 8080 | 9099 | Web UI |

`monitoring-compose.yml`:

| Service | Host Port | 용도 |
|---|---|---|
| Prometheus | 9090 | 메트릭 수집 |
| Grafana | 3000 | 대시보드 (admin / admin) |

---

## Project Conventions

- **빌드 시스템** — Gradle Kotlin DSL (`*.gradle.kts`). 버전 카탈로그 대신 `gradle.properties` 의 BOM/버전 변수로 관리.
- **Lint/Format** — ktlint Gradle 플러그인 적용. `./gradlew ktlintCheck` / `ktlintFormat`.
- **PR 리뷰** — `.coderabbit.yaml` 로 CodeRabbit AI 리뷰 자동 트리거.
- **Editor** — `.editorconfig` 가 들여쓰기/개행을 통일.
- **Commit** — Conventional Commits 권장 (`feat:`, `fix:`, `refactor:`, `chore:`).
- **타임존** — 모든 앱은 부트 시 `Asia/Seoul` 로 강제 설정 (`@PostConstruct`).

---

## Author

**Praesentia-YKM** · [GitHub](https://github.com/Praesentia-YKM)

문의/피드백은 GitHub Issues로 부탁드립니다.

---

## License

`LICENSE` 파일 참조.
