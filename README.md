# Prosojnost in vrstni red izrisa v libGDX 3D

Demonstracijski projekt za predmet **Razvoj računalniških iger (RRI)** (2. pot – raziskava konkretnega vidika 3D-pogona).

* **Izbrana tema:** `libGDX 3D — Geometrija in sredstva — Prosojnost`
* **Cilj preizkusa:** Preizkusiti delovanje prosojnih 3D-objektov, vpliv vrstnega reda izrisa, pisanje v globinski medpomnilnik (`depthMask`), različne načine mešanja barv ter alfa izrez (`AlphaTest`) in kritično oceniti zmogljivosti ogrodja libGDX na tem področju.

---

## 1. Utemeljitev izbire tehnologije in teme

Za raziskavo sem izbral ogrodje **libGDX (3D API)** in temo **Prosojnost**, saj se prosojnost v 3D-grafiki bistveno razlikuje od 2D-izrisa. Medtem ko v 2D zadostuje ročni izris slojev od zadaj naprej (slikarjev algoritem), 3D-scena uporablja **globinski medpomnilnik (depth buffer)**, zaradi katerega se kamera lahko prosto vrti okoli objektov.

Pri neprosojnih objektih vrstni red izrisa ni ključen, ker globinski preizkus samodejno poskrbi, da so vidne le najbližje ploskve. Pri polprosojnih 3D-objektih pa to ne deluje več samoumevno:
* če prosojen objekt zapiše svojo globino v globinski medpomnilnik (`depthMask = true`) in se izriše pred bolj oddaljenim prosojnim objektom, grafična kartica oddaljeni objekt v celoti zavrže;
* če je vrstni red izrisa pri klasičnem alfa mešanju napačen, barvna mešanica ne ustreza prostorski globini.

Ker smo pri predmetu obravnavali osnove 3D-izrisa v libGDX (`ModelBuilder`, `ModelInstance`, `PerspectiveCamera`, `ModelBatch`) brez obravnave 3D-prosojnosti, je ta tema neposredno uporabna nadgradnja obstoječega znanja in omogoča jasno vizualno ter tehnično vrednotenje.

---

## 2. Scenariji možne uporabe

Prosojnost in nadzor nad vrstnim redom izrisa sta v 3D-igrah nepogrešljiva v številnih scenarijih:

1. **Steklene površine in okna stavb** – prosojna okna, skozi katera igralec vidi notranjost prostorov ali nasprotnike.
2. **Kabine vozil in vizirji** – polprosojna vetrobranska stekla v dirkalnih igrah in simulatorjih letenja.
3. **Vodne površine** – jezera, reke in bazeni, kjer je skozi polprosojno površino vidno dno ali podvodni objekti.
4. **Energijski ščiti in silovna polja** – učinki z aditivnim mešanjem okoli likov, vesoljskih ladij ali baz.
5. **Hologrami in 3D-uporabniški vmesniki v svetu igre** – svetleči prikazi zemljevidov, oznak ciljev ali futurističnih zaslonov.
6. **Predogled postavitve objektov (ghost preview)** – polprosojen prikaz zgradbe ali pohištva pred postavitvijo v strateških in gradbenih igrah.
7. **Zatemnitev oziroma prosojnost ovir pred kamero** – stene ali strehe, ki postanejo polprosojne, ko zakrivajo pogled tretjeosebne kamere na igralca.
8. **Rastlinje, mreže in ograje z alfa izrezom (`AlphaTest`)** – listje, trava ali žične ograje na preprostih ploskvah, kjer oster izrez odpravi težave z vrstnim redom izrisa.
9. **Posebni učinki nevidnosti in duhov** – liki ali nasprotniki z dinamično spreminjajočo se vrednostjo `opacity`.

---

## 3. Opis postopka in implementacije

Demonstracija je zgrajena kot samostojen namizni projekt (`core` + `lwjgl3`) z generatorjem `gdx-liftoff`. Celotna 3D-scena je ustvarjena programsko z razredom `ModelBuilder` (brez zunanjih 3D-modelov), tekstura za preizkus alfa izreza pa je generirana v kodi z razredom `Pixmap`.

### Struktura kode (`core`)

* **`si.um.feri.vaupot.prosojnost.TransparencyGame`** – glavni razred (`ApplicationAdapter`), ki pripravi 3D-sceno, kamero (`PerspectiveCamera` + `CameraInputController`), osvetlitev (`Environment`), oba izrisovalnika `ModelBatch`, preklope materialov in slovenski HUD z razširitvijo `gdx-freetype`.
* **`si.um.feri.vaupot.prosojnost.NoOpRenderableSorter`** – lastna implementacija vmesnika `RenderableSorter` s prazno metodo `sort(...)`, ki ohrani prvotni vrstni red oddaje objektov v izris in služi kot kontrolni primer brez razvrščanja.
* **`si.um.feri.vaupot.prosojnost.BuildingPreviewDemo`** – praktični primer predogleda postavitve objektov (*"ghost" preview*) na 3D-mreži s programsko zgrajenim stranskim menijem (`Scene2D` `Stage` + `Table`), pripenjanjem na mrežo in brisanjem elementov.

### Sestava demonstracijske scene

Scena je razdeljena na tri dele na skupni neprosojni podlagi z mrežo:

* **Sredina (3 zaporedne polprosojne plošče):** rdeča (spredaj), zelena (v sredini) in modra (zadaj) pred neprosojnim sivim stebrom. V seznam `allInstances` so namenoma dodane **od spredaj nazaj**, da se ob izklopu razvrščanja takoj pokaže napaka.
* **Desno (presekajoči se polprosojni plošči):** oranžna in turkizna plošča, postavljeni pravokotno ena skozi drugo v obliki križa. Ta primer preizkuša omejitev razvrščanja na ravni celotnega objekta.
* **Levo (vzorčna plošča za `AlphaTest`):** plošča s proceduralno teksturo `RGBA8888` (poln rob, mehak prosojen prehod in popolnoma prosojna sredinska odprtina) pred neprosojno rumeno kocko.

### Ključni mehanizmi libGDX 3D

* **`BlendingAttribute`** – vklopi alfa mešanje in določa enačbo mešanja (`GL_SRC_ALPHA`, `GL_ONE_MINUS_SRC_ALPHA` za klasično prosojnost ali `GL_SRC_ALPHA`, `GL_ONE` za aditivno mešanje) ter stopnjo neprosojnosti (`opacity`).
* **`DepthTestAttribute`** – z zastavico `depthMask` nadzira, ali objekt zapisuje vrednosti v globinski medpomnilnik (`false` za polprosojne objekte, `true` za neprosojne ali objekte z alfa izrezom).
* **`DefaultRenderableSorter`** – privzeti razvrščevalnik v `ModelBatch`, ki samodejno loči neprosojne objekte (riše jih najprej) od prosojnih (riše jih zadnje, razvrščene od najbolj oddaljenega proti najbližjemu glede na razdaljo do kamere).
* **`FloatAttribute.createAlphaTest(0.5f)`** – zavrže fragmente z alfo pod nastavljenim pragom. Posebnost privzetega `DefaultShader` v libGDX je, da mora `BlendingAttribute` ostati prisoten na materialu (z `blended = false`), sicer senčnik praga za alfa izrez ne aktivira.

---

## 4. Navodila za zagon in uporabo

### Zahteve
* Java JDK (17 ali novejši)
* Gradle (vključen kot Gradle Wrapper `gradlew`) ali Android Studio / IntelliJ IDEA

### Zagon projekta

1. Kloniraj repozitorij:
   ```bash
   git clone <URL_TVOJEGA_REPOZITORIJA>
   cd rri-libgdx3d-prosojnost
   ```
2. Zaženi namizno aplikacijo iz terminala:
    * **Windows:**
      ```bat
      gradlew.bat lwjgl3:run
      ```
    * **Linux / macOS:**
      ```bash
      ./gradlew lwjgl3:run
      ```
    * **Android Studio:** odpri projekt, v pogledu `Project` poišči `lwjgl3/src/main/java/si/um/feri/vaupot/prosojnost/lwjgl3/Lwjgl3Launcher.java` in zaženi razred.

*(Opomba: za prikaz šumnikov na HUD-u program uporabi `assets/fonts/font.ttf` prek `gdx-freetype`; če datoteke ni, samodejno preklopi na privzeti `BitmapFont`.)*

### Upravljanje in tipke

| Vhod | Funkcija |
| :--- | :--- |
| **Miška (levi klik + vlečenje)** | Vrtenje kamere okoli scene |
| **Miška (desni klik + vlečenje)** | Premikanje kamere (pan) |
| **Kolešček miške** | Približevanje / oddaljevanje (zoom) |
| **`1`** | Preklop razvrščanja: `DefaultRenderableSorter` (VKL.) / `NoOpRenderableSorter` (IZKL.) |
| **`2`** | Preklop pisanja globine (`depthMask`): `FALSE` / `TRUE` |
| **`3`** | Preklop načina mešanja: klasično alfa mešanje / aditivno mešanje |
| **`4`** | Preklop leve plošče: gladka polprosojnost (`Blending`) / trdi alfa izrez (`AlphaTest`) |
| **`Q` / `E`** | Zmanjšanje / povečanje neprosojnosti (`opacity` od 10 % do 100 %) |
| **`R`** | Ponastavitev kamere in vseh nastavitev na začetno stanje |
| **`TAB`** | Preklop med tehničnim preizkusom in praktičnim primerom (*Predogled postavitve*) |
| **`ESC`** | Izhod iz aplikacije |

---

## 5. Zaslonski posnetki in opažanja

### 5.1 Pravilno razvrščanje in izklopljen `depthMask`
Privzeto stanje (`DefaultRenderableSorter` vklopljen, `depthMask = false`, klasično alfa mešanje). Sredinske rdeča, zelena in modra plošča se pravilno prelivajo z vseh zornih kotov, za njimi pa ostaja viden neprosojni steber.

![Pravilno razvrščanje in izklopljen depthMask](images/img.png)

### 5.2 Napaka brez razvrščanja in z vklopljenim `depthMask`
Ob izklopljenem razvrščanju (`1`) in vklopljenem pisanju v globinski medpomnilnik (`2`) se rdeča plošča izriše prva in zapiše svojo globino. Grafična kartica nato pri globinskem preizkusu zavrže fragmente zelene in modre plošče za njo, zato zadnji plošči izgineta.

![Napaka brez razvrščanja in z vklopljenim depthMask](images/img_1.png)

### 5.3 Omejitev razvrščanja pri presekajočih se objektih
Tudi ob vklopljenem `DefaultRenderableSorter` in `depthMask = false` se pri presekajočih se ploščah (desni križ) pojavi vizualna napaka: ena celotna plošča je narisana pred drugo, zato je ena polovica križa vedno napačno prekrita. Pri vrtenju kamere prekrivanje nenadno »preskoči«.

![Omejitev razvrščanja pri presekajočih se ploščah](images/img_2.png)

### 5.4 Aditivno mešanje (`GL_SRC_ALPHA`, `GL_ONE`)
Pri aditivnem mešanju se barve seštevajo, kar ustvari učinek svetlobe oziroma holograma. Ker je seštevanje komutativno (`A + B = B + A`), pri `depthMask = false` vrstni red izrisa (preklop tipke `1`) ne vpliva več na končni videz.

![Aditivno mešanje](images/img_3.png)

### 5.5 Gladka polprosojnost v primerjavi z alfa izrezom (`AlphaTest`)
Na levi plošči s proceduralno teksturo `AlphaTest` (prag `0.5`) odstrani mehke prehode in ustvari oster rob. Prednost tega pristopa je, da lahko ostane `depthMask = true`, objekt pa se obnaša kot neprosojen in ne zahteva razvrščanja po globini.

![Primerjava z alfa izrezom](images/img_4.png)

---

## 6. Praktični primer: Predogled postavitve objektov ("Ghost" Preview)

Poleg tehničnega testa osnovnih nastavitev prosojnosti projekt vključuje tudi praktičen, v igrah pogosto uporabljen učinek **predogleda postavitve objektov** (tipičen za strateške in gradbene igre). V ta pogled preklopimo s tipko **`TAB`**.

### Kako deluje učinek prosojnosti
* **Pripenjanje na mrežo (*grid snapping*):** položaj miške se z žarkom (`camera.getPickRay`) preslika na talno ravnino `y = 0` in zaokroži na celico mreže `12 × 12`.
* **Polprosojen predogled:** predogled uporablja `BlendingAttribute` in `DepthTestAttribute(false)`. Če je polje prosto, se prikaže **polprosojno zeleno**; ob trčenju z obstoječim objektom ali ob robu mreže postane **utripajoče rdeč** (dinamična sprememba `opacity` s sinusno funkcijo), postavitev pa je onemogočena.
* **Postavljeni elementi in steklene stene:** ob kliku se postavi trden neprosojen 3D-objekt (**Blok**, **Stolp**, **Zid**) ali polprosojna **Steklena stena**, ki tudi po postavitvi uporablja `BlendingAttribute` in v praksi preverja pravilno razvrščanje več prosojnih površin hkrati.
* **Način brisanja:** ob izbiri načina **Briši** v stranskem meniju se objekt pod kazalcem (zaznan z `Intersector.intersectRayBounds`) obda s polprosojnim rdečim poudarkom, levi klik pa ga odstrani.

### Upravljanje v načinu predogleda postavitve

| Vhod | Funkcija |
| :--- | :--- |
| **Levi klik na mrežo / objekt** | Postavitev izbranega elementa (način *Postavi*) ali brisanje objekta (način *Briši*) |
| **Desni klik + vlečenje** | Vrtenje kamere okoli mreže |
| **Srednji klik + vlečenje** | Premikanje kamere (pan) |
| **Kolešček miške** | Približevanje / oddaljevanje (zoom) |
| **`SPACE`** (ali gumb v meniju) | Vrtenje elementa za 90° |
| **`R`** (ali gumb v meniju) | Ponastavitev kamere |
| **`TAB`** (ali gumb v meniju) | Preklop nazaj na tehnični preizkus |

### Zaslonski posnetki in video demonstracija

*Posnetek veljavnega (zelenega) predogleda in postavljenih prosojnih steklenih sten:*
![Predogled postavitve - veljavno polje](images/img_5.png)

*Posnetek zaznanega trčenja (utripajoč rdeč predogled) ali izbire objekta za brisanje:*
![Predogled postavitve - zasedeno polje ali brisanje](images/img_6.png)

### Video predstavitev


https://github.com/user-attachments/assets/fa99497f-4142-407c-97bb-a5ddbc817ed1





https://github.com/user-attachments/assets/2027fe25-d1ce-4a79-b2a1-72af52b519b4



---

## 7. Kritična ocena rezultata

### Prednosti pristopa v libGDX 3D
* **Samodejna osnovna podpora:** `ModelBatch` že privzeto uporablja `DefaultRenderableSorter`, zato za enostavne, med seboj ločene prosojne objekte (npr. okna, zaporedne plošče, preprosti učinki) ne potrebujemo lastnega algoritma razvrščanja.
* **Natančen nadzor nad OpenGL stanjem:** z `BlendingAttribute`, `DepthTestAttribute` in `FloatAttribute` ima razvijalec neposreden nadzor nad funkcijami mešanja, globinskim zapisovanjem in alfa izrezom, hkrati pa lahko `RenderableSorter` po potrebi v celoti zamenja.
* **Dobra zmogljivost za preproste primere:** ločeno obravnavanje `AlphaTest` materialov in aditivnega mešanja omogoča, da se izognemo nepotrebnemu razvrščanju povsod, kjer polna polprosojnost ni potrebna.

### Omejitve in slabosti
* **Razvrščanje le na ravni objekta (ne trikotnikov):** `DefaultRenderableSorter` razvršča objekte glede na eno samo referenčno točko (izhodišče transformacije / središče omejevalnega kvadra). Pri presekajočih se prosojnih objektih (primer desnega križa), zelo velikih ploščah ali konkavnih prosojnih mrežah pride do vidnih artefaktov, ki jih privzeti cevovod ne zna rešiti.
* **Brez vgrajene podpore za OIT (Order-Independent Transparency):** za povsem natančno prosojnost poljubnih presekajočih se oblik (npr. *Weighted Blended OIT* ali *Depth Peeling*) je v libGDX treba napisati lastne senčnike GLSL in večprehodni izris s `FrameBuffer`.
* **Neintuitivna povezava `AlphaTest` in `BlendingAttribute`:** v privzetem `DefaultShader` samo dodajanje `FloatAttribute.createAlphaTest(...)` ne zadošča brez prisotnega `BlendingAttribute` (z `blended = false`), kar ni očitno brez pregleda izvorne kode senčnika.
* **Brez vizualnega urejevalnika materialov:** v primerjavi z igralnimi pogoni, kot sta Godot ali Unity, moramo vse atribute materialov, mešanja in globine nastavljati ročno v programski kodi, kar podaljša iteriranje pri nastavljanju videza.

### Sklepna ocena
Za manjše in srednje 3D-projekte z ločenimi prosojnimi elementi, aditivnimi učinki ali teksturami z alfa izrezom je vgrajena podpora v libGDX 3D popolnoma zadostna in pregledna. Pri grafično zahtevnejših scenah s kompleksnimi, presekajočimi se prosojnimi modeli pa hitro doseže meje osnovnega razvrščanja in zahteva bodisi skrbno razdelitev geometrije na manjše ločene dele bodisi lastne senčnike.

---

## 7. Viri

* [libGDX Wiki – 3D Graphics](https://libgdx.com/wiki/graphics/3d/quick-start)
* [libGDX Wiki – Material and Environment](https://libgdx.com/wiki/graphics/3d/material-and-environment)
* [libGDX API – BlendingAttribute](https://javadoc.io/doc/com.badlogicgames.gdx/gdx/latest/com/badlogic/gdx/graphics/g3d/attributes/BlendingAttribute.html)
* [libGDX API – DepthTestAttribute](https://javadoc.io/doc/com.badlogicgames.gdx/gdx/latest/com/badlogic/gdx/graphics/g3d/attributes/DepthTestAttribute.html)
* [libGDX API – DefaultRenderableSorter](https://javadoc.io/doc/com.badlogicgames.gdx/gdx/latest/com/badlogic/gdx/graphics/g3d/utils/DefaultRenderableSorter.html)
