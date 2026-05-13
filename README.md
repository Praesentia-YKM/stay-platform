# stay-platform

숙박(Stay) 도메인 백엔드 프로젝트. Spring Boot 3.4 + Java 21 기반 멀티모듈 구성.

## Getting Started

### Environment

`local` 프로필에서 사용할 인프라(MySQL, Redis, Kafka)를 `docker-compose`로 제공합니다.

```shell
docker-compose -f ./docker/infra-compose.yml up
```

### Monitoring

`local` 환경 모니터링용 Prometheus + Grafana 스택입니다. 애플리케이션 실행 후 **http://localhost:3000** 에 접속해 `admin/admin`으로 로그인하면 됩니다.

```shell
docker-compose -f ./docker/monitoring-compose.yml up
```

### Build & Run

```shell
./gradlew build
./gradlew :apps:stay-api:bootRun
```

## Multi-Module Structure

각 모듈의 위계와 역할을 명확히 분리합니다.

- **apps**: 실행 가능한 `SpringBootApplication` 단위
- **modules**: 특정 도메인에 의존하지 않는 reusable configuration
- **supports**: logging, monitoring 등 부가 기능 add-on

```
Root
├── apps ( spring-applications )
│   ├── 📦 stay-api
│   ├── 📦 stay-batch
│   └── 📦 stay-streamer
├── modules ( reusable-configurations )
│   ├── 📦 jpa
│   ├── 📦 redis
│   └── 📦 kafka
└── supports ( add-ons )
    ├── 📦 jackson
    ├── 📦 monitoring
    └── 📦 logging
```

## Tech Stack

- Java 21, Spring Boot 3.4.4, Spring Cloud 2024.0.1
- JPA (Hibernate) + QueryDSL
- MySQL 8.0, Redis 7.0, Kafka 3.5
- JUnit 5, Testcontainers, Mockito, Instancio
