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

> 마인크래프트가 2026년부터 연도 기반 버전 표기로 바뀌었습니다. 1.21 계열의 마지막은
> 1.21.11이며 지원이 종료되었습니다. 1.16.5용 원본은 `master` 브랜치에 있습니다.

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

## 알려진 특성

- `/item replace` 같은 명령어는 인벤토리 클릭 이벤트를 거치지 않으므로 **잠긴 칸도 덮어씁니다.**
- 마인크래프트는 인벤토리 갱신 패킷을 그 인벤토리의 주인에게만 보냅니다. 그래서 A가 바꾼
  내용이 B의 화면에는 B가 뭔가 조작하기 전까지 반영되지 않을 수 있습니다. 서버가 들고 있는
  데이터는 항상 일치합니다.

## 26.2 포팅 노트

인벤토리 공유는 접속 시 NMS 내부 필드를 리플렉션으로 공용 객체에 바꿔치기해서 구현합니다.
1.16.5에서는 `PlayerInventory`의 네 필드(`items` / `armor` / `extraSlots` / `f`)를 바꿨지만,
26.2에서는 구조가 바뀌어 두 개만 공유하면 됩니다.

- `Inventory.items` — 본체 36칸
- `EntityEquipment.items` — 방어구와 오프핸드

**주의:** 플레이어는 `EntityEquipment`가 아니라 하위 클래스인 `PlayerEquipment`를 사용합니다.
이 클래스는 특정 플레이어에 묶여서 `MAINHAND` 요청을 그 플레이어의
`inventory.getSelectedItem()`으로 넘겨줍니다. 장비 객체를 통째로 교체하면 이 처리가 사라져
주손이 항상 빈손으로 읽히고, 블록 설치와 아이템 사용이 조용히 멈춥니다.
객체는 그대로 두고 **내부 `EnumMap`만** 공유해야 합니다.

또한 `final` 필드를 리플렉션으로 바꾸는 방식은 JDK 26의
[JEP 500](https://openjdk.org/jeps/500)부터 경고가 발생하며, 이후 릴리스에서 예외로 바뀔
예정입니다. 그때는 서버 실행 옵션에 `--illegal-final-field-mutation=allow`가 필요합니다.

## 라이선스

[GNU General Public License v3.0](LICENSE.md)

원작자 [monun](https://github.com/monun) — 원본 저장소는
[monun/inv-captive](https://github.com/monun/inv-captive)입니다.
