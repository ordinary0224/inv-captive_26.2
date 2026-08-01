# InvCaptive (불편한 동거)

[![](https://img.youtube.com/vi/bUziXPSoP30/0.jpg)](https://www.youtube.com/watch?v=bUziXPSoP30 "InvCaptive 소개 영상")

서버의 **모든 플레이어가 인벤토리 하나를 공유**하는 마인크래프트 플러그인입니다.
누가 아이템을 주우면 다른 사람 인벤토리에도 그대로 나타나고, 갑옷도 같이 입습니다.

시작하면 인벤토리 전체가 배리어 블록으로 잠기고 단 한 칸만 쓸 수 있습니다.
잠긴 칸은 **정해진 종류의 블록을 파괴할 때마다 하나씩** 풀립니다.
어떤 블록이 어떤 칸을 여는지는 시드로 무작위 결정됩니다.

## 요구사항

| | 버전 |
|---|---|
| 서버 | Paper **26.2** |
| Java | **25** 이상 |


## 빌드

```bash
./gradlew build
```

`build/libs/InvCaptive.jar`이 생성됩니다. Kotlin 런타임이 jar 안에 포함되어 있어
서버에 별도 플러그인을 설치할 필요가 없습니다.

로컬 테스트 서버(`.paper/plugins/`)로 바로 복사하려면:

```bash
./gradlew paper
```

> Windows에서는 `.\gradlew.bat`을 사용하고, Gradle이 JDK를 찾지 못하면
> `JAVA_HOME`을 JDK 25 경로로 지정하세요.

## 명령어

권한은 모두 `invcaptive.command`(기본 OP)입니다.

| 명령어 | 설명 |
|---|---|
| `/invcaptive` | 인벤토리 전체를 배리어로 잠급니다. 첫 칸만 비워둡니다 |
| `/invcaptive blocks` | 현재 시드에서 어떤 블록이 어떤 칸을 여는지 목록으로 보여줍니다 |
| `/invcaptive verify` | 접속자들이 실제로 공용 인벤토리를 가리키는지 점검합니다 |

## 설정

`plugins/InvCaptive/`

| 파일 | 내용 |
|---|---|
| `config.yml` | `seed` — 블록과 슬롯의 대응을 결정합니다. 지우면 새로 뽑습니다 |
| `inventory.yml` | 공유 인벤토리의 내용. 지우면 빈 상태로 시작합니다 |


## 변경 사항

이 저장소는 [monun/inv-captive](https://github.com/monun/inv-captive)의 수정본입니다.
2026년 8월, 원본 1.16.5 버전을 마인크래프트 26.2로 이식했습니다.

- 빌드 환경을 Gradle 9 · Kotlin 2 · JDK 25 · paperweight-userdev로 이관
- 인벤토리 공유 로직을 26.2의 NMS 구조(`Inventory.items` + `EntityEquipment.items`)에 맞게 재작성
- 채팅 출력을 Adventure 컴포넌트로 교체 (블록 이름이 클라이언트 언어로 표시됨)
- 테스트용 `blocks` · `verify` 명령어 추가
- 플레이어 퇴장 시 인벤토리가 저장되지 않던 문제 수정

자세한 내용은 커밋 히스토리를 참고하세요.

## 라이선스

[GNU General Public License v3.0](LICENSE.md)

원작자 [monun](https://github.com/monun) — 원본 저장소는
[monun/inv-captive](https://github.com/monun/inv-captive)입니다.
