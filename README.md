# 팀 프로젝트 협업 도구 (Team Project Collaboration Tool)

대학생 팀 프로젝트를 위한 **업무 분담·일정 관리 데스크톱 앱**입니다. 칸반 보드로 업무를 나누고, 캘린더와 D-day 알림으로 일정을 관리하며, 팀 데이터를 읽는 **AI 챗봇**에게 프로젝트 관련 질문을 할 수 있습니다.

> 선문대학교 SW중심대학사업단 기업연계 프로젝트 (JAVA응용프로젝트)

## 주요 기능

- **홈** : 프로젝트 정보, 프로젝트 전체 진행률, 마감 임박 업무, 오늘 일정, D-day 일정, 최근 인수인계를 한눈에 보기
- **프로젝트** : 칸반 보드(할 일 / 진행 중 / 완료), 업무 추가·이동·삭제, 프로젝트 추가·삭제
- **업무 인수인계** : 담당자 변경 시 메모를 남기고 이력 기록
- **팀원** : 팀원 관리(이름·학번·역할)와 주간 일정표
- **캘린더** : 연간 → 월간 → 일별 일정 관리, D-day 알림 설정(당일/1일/3일/7일 전)
- **알림 push** : 마감 임박 업무, 곧 시작하는 일정, D-day를 시스템 트레이 알림과 팝업으로 안내
- **AI 챗봇** : 팀 데이터(팀원·업무·일정·인수인계)를 바탕으로 학교 LLM API를 활용하여 다음 기능 제공
  - 자동 업무 분배
  - 프로젝트 예상 질문 생성

## 기술 스택

| 구분 | 내용 |
| --- | --- |
| 언어 | Java 17 이상 |
| UI | Java Swing |
| DB | MySQL (JDBC) |
| AI | 선문대 LLM API (`gemma-4-26b`), 외부 라이브러리 없이 `java.net.http` 사용 |

## 파일 구조

```text
src/javaproject_06/
├── Main.java            # 메인 프레임, 홈 화면, 챗봇 화면 및 프로젝트 진행률 표시
├── Store.java           # 화면용 데이터 보관, 공통 UI, 알림(Notifier)
├── ProjectPanel.java    # 칸반 보드 + 인수인계 + 프로젝트 관리
├── TeamPanel.java       # 팀원 관리 + 주간 일정표
├── CalendarPanel.java   # 연간/월간 캘린더 + 일정 추가·삭제
├── AiAssistant.java     # 팀 데이터를 활용한 AI 챗봇 처리
├── LlmClient.java       # LLM API 호출 (HTTP, JSON 직접 처리)
├── DBConnection.java    # MySQL 연결
└── DB.java              # SQL 읽기/쓰기 (project, team_member, task)
```

## 실행 방법

1. **MySQL 준비** : `team_project` 데이터베이스에 `project`, `team_member`, `task` 테이블을 만듭니다.
2. **환경변수 설정** (코드에 비밀번호·키를 쓰지 않습니다)
   - `DB_PASSWORD` : MySQL root 비밀번호
   - `SUNMOON_API_KEY` : 학교 LLM API 키 (없어도 앱은 실행되며, 챗봇만 설정 안내가 나옵니다)
3. **MySQL JDBC 드라이버**(mysql-connector-j)를 클래스패스에 추가합니다.
4. `javaproject_06.Main` 을 실행합니다.

## 참고

- 일정(캘린더)과 인수인계는 아직 DB 테이블이 없어 **메모리에만 저장**됩니다. (앱을 닫으면 사라짐)
- DB 연결에 실패하면 안내 메시지가 뜨고 빈 화면으로 실행됩니다.
- 홈 화면에서 프로젝트 전체 진행률을 확인할 수 있습니다.
- AI 챗봇은 자동 업무 분배와 프로젝트 예상 질문 생성 기능을 제공합니다.
