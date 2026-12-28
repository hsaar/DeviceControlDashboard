# Device Control Dashboard (프론트엔드)

Spring Boot 프로젝트(`DevicelDashboard`)에 포함된 React + Vite 화면입니다.

## 화면 개발

```
npm i
npm run dev
```

`/api` 요청은 `localhost:8080`의 Spring Boot로 전달됩니다.

## Spring Boot에 반영

`npm run build`를 실행하면 결과가 `../src/main/resources/static`에 들어가고, Spring Boot를 다시 실행하면 `localhost:8080`에서 보입니다.
`mvnw package`는 이 과정을 자동으로 실행합니다.

화면 주소를 추가하면 `config/WebConfig.java`에도 등록해야 새로고침할 때 404가 나지 않습니다.

디자인 원본: https://www.figma.com/design/U28tFwl859QyGkMm8ob69o/Device-Control-Dashboard
