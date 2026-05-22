# QuantCheck Mobile

Kotlin 기반 Android 네이티브 앱입니다. UI는 Jetpack Compose와 Material 3로 구현했고, WebView 없이 Cloud Run 백엔드 API와 직접 통신합니다.

## 제출 자료

- 프로젝트 정리: [PROJECT_SUMMARY.md](PROJECT_SUMMARY.md)
- 시연 영상: https://drive.google.com/file/d/1A_0vKe6DdcgHgA43srNA0Y06wDJHHxzC/view?usp=sharing
- 발표 자료 PDF: https://drive.google.com/file/d/1_XUlPtPixjGzO1fiLwK6KmDdu1rgBvuf/view?usp=sharing
- 백엔드 API: https://quantcheck-api-salmhueoba-du.a.run.app/api/v1/

## 주요 기능

- 이메일 회원가입/로그인
- Google/Kakao OAuth 로그인
- JWT access/refresh token 저장 및 자동 인증
- 전략 생성, 전략 목록, 백테스트 실행 상태, 결과 상세 조회
- 수익률, 비용 반영, 리스크, Walk-forward, Monte Carlo, 거래내역 화면
- 학습/기록/설정 탭

## 기술 스택

- Kotlin
- Jetpack Compose
- Material 3
- Navigation Compose
- OkHttp
- Kotlinx Serialization
- AndroidX Credentials
- AndroidX Security Crypto
- Kakao Android SDK

## 빌드

Java 17 이상과 Android SDK가 필요합니다.

```bash
BASE_URL="https://quantcheck-api-salmhueoba-du.a.run.app/api/v1/" \
GOOGLE_ANDROID_CLIENT_ID="1043079409114-0jct9ucbga8n179f6ljj3tuko9ud0j1m.apps.googleusercontent.com" \
GOOGLE_WEB_CLIENT_ID="1043079409114-gpmn3hmpik462ommf2h4lgbhae52f84c.apps.googleusercontent.com" \
KAKAO_NATIVE_APP_KEY="e2ea70674656142f7fb332b0d00c4b33" \
./scripts/build-android.sh
```

실기기 설치:

```bash
adb install -r android-app/build/outputs/apk/debug/android-app-debug.apk
adb shell monkey -p app.quantcheck 1
```

## 프로젝트 구조

- `android-app/src/main/java/app/quantcheck/MainActivity.kt`: Compose 화면, 네비게이션, API 연동, 상태 관리
- `android-app/src/main/AndroidManifest.xml`: 앱 권한, OAuth redirect 설정
- `scripts/build-android.sh`: 제출용 APK 빌드 스크립트
