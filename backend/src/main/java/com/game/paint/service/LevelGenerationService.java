package com.game.paint.service;

import com.game.paint.model.Direction;
import com.game.paint.model.Level;
import com.game.paint.model.Position;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class LevelGenerationService {

    // Mažiausias ir didžiausias grid'o (NxN) dydis, kurį lygiai gali turėti.
    private static final int MIN_GRID_SIZE = 6;
    private static final int MAX_GRID_SIZE = 10;

    // Kas kiek lygių grid'o dydis paauga per 1 (t.y. kas LEVELS_PER_SIZE_TIER
    // lygių žaidėjas gauna vienu langeliu didesnį grid'ą, kol pasiekia MAX).
    private static final int LEVELS_PER_SIZE_TIER = 5;

    // Kiek DFS žingsnių (solve() kvietimų) leidžiama VIENAM bandymui
    // (attempGeneration kvietimui), prieš tai bandymą atmetant kaip "per ilgai
    // ieško". Apsauga nuo eksponentinio backtracking sprogimo tankiuose grid'uose.
    private static final int MAX_BACKTRACK_STEPS_PER_ATTEMPT = 800_000;

    // Kiek kartų daugiau nei totalCells leidžiama takui (path.size()) išaugti,
    // prieš atmetant kaip nepavykusį. Kadangi kiekvienas run'as gali nudažyti
    // >1 langelį per vieną Direction, path.size() paprastai << totalCells, bet
    // ši riba saugo nuo patologinių atvejų (daug vienetinių žingsnių iš eilės).
    private static final int MAX_PATH_LENGTH_MULTIPLIER = 8;

    // Bendras laiko biudžetas VISAM lygio generavimui (visiems bandymams kartu,
    // pirmajai — griežčiausiai — kokybės pakopai). Jei per tiek laiko
    // nerandama - reikalavimai automatiškai atlaisvinami (žr. generateLevelInternal).
    private static final long HARD_TIMEOUT_MS = 60_000;

    // Minimalus/maksimalus leidžiamas kliūčių santykis MAŽIAUSIAME grid'e
    // (dydžio MIN_GRID_SIZE). Didesniems grid'ams riba auga pagal
    // RATIO_GROWTH_PER_SIZE (žr. minObstacleRatio/maxObstacleRatio žemiau).
    private static final double BASE_MIN_OBSTACLE_RATIO = 0.22;
    private static final double BASE_MAX_OBSTACLE_RATIO = 0.36;

    // Kiek min/max obstacle ratio paauga už KIEKVIENĄ grid dydžio vienetą virš
    // MIN_GRID_SIZE. T.y. didesni grid'ai gauna proporcingai daugiau kliūčių —
    // tai kompensuoja tai, kad didesniame grid'e ta pati absoliuti kliūčių
    // skaičiaus paklaida sudaro mažesnę dalį viso ploto.
    private static final double RATIO_GROWTH_PER_SIZE = 0.011;

    // Kiek IŠ 4 galimų krypčių (UP/DOWN/LEFT/RIGHT) takas privalo panaudoti
    // bent kartą, kad būtų priimtas STRICT pakopoje.
    private static final int MIN_DISTINCT_DIRECTIONS = 3; // iš 4 galimų

    // Kokia dalis (0.0-1.0) žingsnių take turi būti POSŪKIAI (t.y. kryptis
    // skiriasi nuo ankstesnės), kad takas nebūtų vien ilgi tiesūs ruožai.
    private static final double MIN_TURN_RATIO = 0.25;

    /**
     * Kokybės reikalavimų "pakopa". Pradedame nuo STRICT, ir jei per laiko
     * biudžetą nerandame nieko, laipsniškai atlaisviname iki LOOSE, o galiausiai
     * iki NONE (bet koks validus, pilną grid'ą padengiantis sprendimas).
     * Tai garantuoja, kad generavimas NIEKADA nekabo amžinai.
     *
     * enforceObstacleRatio == false (NONE pakopoje) reiškia, kad kliūčių
     * skaičius apskritai netikrinamas — priimamas BET KOKS pilnas sprendimas,
     * net jei jame 0 kliūčių arba beveik visas grid'as yra kliūtys.
     */
    private enum QualityTier {
        STRICT(MIN_DISTINCT_DIRECTIONS, MIN_TURN_RATIO, true),
        MEDIUM(2, 0.15, true),
        LOOSE(2, 0.0, true),
        NONE(0, 0.0, false);

        final int minDistinctDirections;
        final double minTurnRatio;
        final boolean enforceObstacleRatio;

        QualityTier(int minDistinctDirections, double minTurnRatio, boolean enforceObstacleRatio) {
            this.minDistinctDirections = minDistinctDirections;
            this.minTurnRatio = minTurnRatio;
            this.enforceObstacleRatio = enforceObstacleRatio;
        }
    }

    /**
     * Viešas įėjimo taškas. Generavimas vyksta ATSKIRAME thread'e su padidintu
     * (16MB) stack'u — tai būtina, nes solve() yra REKURSYVUS ir gilesniuose
     * grid'uose / ilgesnėse backtracking šakose gali pasiekti standartinį
     * (paprastai ~1MB) JVM stack limitą ir mesti StackOverflowError.
     */
    public Level generateLevel(int levelNumber) {
        AtomicReference<Level> resultRef = new AtomicReference<>();
        AtomicReference<Throwable> errorRef = new AtomicReference<>();

        Thread worker = new Thread(null, () -> {
            try {
                resultRef.set(generateLevelInternal(levelNumber));
            } catch (Throwable e) {
                errorRef.set(e);
            }
        }, "level-generator", 16 * 1024 * 1024);

        worker.start();
        try {
            worker.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Lygio generavimas nepavyko", e);
        }

        if(errorRef.get() != null) {
            throw new IllegalStateException("Nepavyko sugeneruoti lygio " + levelNumber, errorRef.get());
        }
        return resultRef.get();
    }

    /**
     * Patikrina, ar UŽBAIGTAS takas (path) atitinka duotos kokybės pakopos
     * reikalavimus. Tikrinami DU nepriklausomi dalykai:
     *   1) kiek SKIRTINGŲ krypčių iš viso panaudota (distinct.size());
     *   2) kokia dalis žingsnių yra POSŪKIAI (kryptis pasikeitė nuo praeito
     *      žingsnio) — tai vadinama turnRatio.
     * PASTABA: turnRatio NEMATUOJA, KUR take tie posūkiai yra — take gali
     * turėti 90% ilgą tiesų ruožą ir 10% posūkių sankaupą viename gale, ir
     * vis tiek "vidutiniškai" tenkinti MIN_TURN_RATIO. Tai viena iš priežasčių,
     * kodėl vizualiai takas gali atrodyti nevienodai "įdomus" skirtingose
     * grid'o vietose, nors globalus turnRatio yra tenkinamas.
     */
    private boolean meetsQuality(List<Direction> path, QualityTier tier) {
        if (path.isEmpty()) return false;

        Set<Direction> distinct = new HashSet<>(path);
        if (distinct.size() < tier.minDistinctDirections) {
            return false;
        }

        int turns = 0;
        for (int i = 1; i < path.size(); i++) {
            if (path.get(i) != path.get(i - 1)) {
                turns++;
            }
        }
        double turnRatio = (double) turns / path.size();
        return turnRatio >= tier.minTurnRatio;
    }

    /**
     * Grid'o dydis pagal lygio numerį: kas LEVELS_PER_SIZE_TIER lygių grid'as
     * paauga vienu langeliu, kol pasiekia MAX_GRID_SIZE (po to lieka fiksuotas).
     */
    private int gridSizeForLevel(int levelNumber) {
        int grown = MIN_GRID_SIZE + (levelNumber / LEVELS_PER_SIZE_TIER);
        return Math.min(grown, MAX_GRID_SIZE);
    }

    /**
     * Maksimalus VIENO run'o (nepertraukiamo ėjimo viena kryptimi) ilgis šiam
     * konkrečiam lygiui. positionInTier (0..LEVELS_PER_SIZE_TIER-1) mažina šią
     * ribą kiekvienu lygiu TOS PAČIOS grid dydžio pakopos viduje — t.y. pirmas
     * lygis kiekvienoje pakopoje leidžia ilgiausius run'us (lengviausias),
     * o paskutinis prieš dydžio padidėjimą — trumpiausius (sunkiausias,
     * daugiau posūkių/kliūčių priverstas). Riba niekada nemažėja žemiau 2.
     *
     * SVARBU šio parametro poveikis kliūčių pasiskirstymui: kuo MAŽESNIS
     * maxRunLength lyginant su gridSize, tuo DAŽNIAU trueMaxRun (natūrali
     * kliūtis/siena) viršija maxRunLength, tuo DAŽNIAU solve() priverstas
     * pasirinkti runLength < trueMaxRun → statyti naują kliūtį. T.y. mažas
     * maxRunLength = daugiau priverstinių kliūčių, tolygiau paskirstytų per
     * VISĄ taką (nes kiekvienas run'as ribojamas), o ne tik ten, kur natūraliai
     * pritrūksta vietos.
     */
    private int maxRunLengthForLevel(int levelNumber, int gridSize) {
        int positionInTier = levelNumber % LEVELS_PER_SIZE_TIER;
        return Math.max(2, gridSize - 1 - positionInTier);
    }

    // Minimalus/maksimalus leidžiamas kliūčių santykis DUOTAM grid dydžiui
    // (bazė + augimas proporcingai grid dydžiui virš MIN_GRID_SIZE).
    private double minObstacleRatio(int gridSize) {
        return BASE_MIN_OBSTACLE_RATIO + RATIO_GROWTH_PER_SIZE * (gridSize - MIN_GRID_SIZE);
    }

    private double maxObstacleRatio(int gridSize) {
        return BASE_MAX_OBSTACLE_RATIO + RATIO_GROWTH_PER_SIZE * (gridSize - MIN_GRID_SIZE);
    }

    /**
     * PAGRINDINIS orkestratorius. Skaičiuoja grid dydį/maxRunLength šiam
     * lygiui, tada bando kiekvieną QualityTier iš eilės (STRICT → NONE),
     * kiekvienai skirdamas laiko langą (deadline). Kiekvienas bandymas
     * (attempGeneration) naudoja DETERMINUOTĄ seed'ą (levelNumber*1_000_000+attempt),
     * todėl tas pats levelNumber visada generuoja tą patį rezultatą tomis
     * pačiomis sąlygomis (svarbu reprodukuojamumui/testams) — atsitiktinumas
     * yra TARP bandymų (attempt didėja), o ne tarp skirtingų to paties
     * levelNumber iškvietimų.
     */
    public Level generateLevelInternal(int levelNumber) {
        int gridSize = gridSizeForLevel(levelNumber);
        int totalCells = gridSize * gridSize;
        int maxRunLength = maxRunLengthForLevel(levelNumber, gridSize);

        long deadline = System.currentTimeMillis() + HARD_TIMEOUT_MS;

        // Kelios kokybės pakopos - pradedam griežčiausia, atlaisviname jei neranda laiku.
        QualityTier[] tiers = {QualityTier.STRICT, QualityTier.MEDIUM, QualityTier.LOOSE, QualityTier.NONE};

        int attempt = 0;
        for (QualityTier tier : tiers) {
            while (System.currentTimeMillis() < deadline) {
                long seed = levelNumber * 1_000_000L + attempt;
                attempt++;
                Random random = new Random(seed);

                Level level = attempGeneration(random, maxRunLength, gridSize, totalCells, tier);
                if (level != null) {
                    return level; // atitiko šitos pakopos reikalavimus - tinka iškart
                }
            }
            // Šitos pakopos laikas baigėsi - bandome kitą (atlaisvintą) pakopą su NAUJU deadline.
            // Pastaba: kitoms pakopoms skiriama TIK 1/3 pradinio biudžeto — idėja ta, kad
            // jei STRICT nepavyko per pilną HARD_TIMEOUT_MS, tikėtina, jog šiam grid/maxRunLength
            // deriniui STRICT tiesiog per griežtas, tad neverta vėl laukti tiek pat ilgai.
            deadline = System.currentTimeMillis() + (HARD_TIMEOUT_MS / 3);
        }

        // Absoliutus paskutinis bandymas: vien tik pilnas padengimas, jokių kokybės reikalavimų.
        // Tai grynas "safety net" tam atvejui, jei net NONE pakopa laiko limito viduje nerado
        // nieko (labai retas atvejis, bet galimas itin tankiuose/keistuose deriniuose).
        for (int extra = 0; extra < 50; extra++) {
            long seed = levelNumber * 1_000_000L + attempt + extra;
            Random random = new Random(seed);
            Level level = attempGeneration(random, maxRunLength, gridSize, totalCells, QualityTier.NONE);
            if (level != null) {
                return level;
            }
        }

        throw new IllegalStateException(
                "Nepavyko sugeneruoti lygio " + levelNumber + " net su atlaisvintais reikalavimais. " +
                        "Patikrinkite ar maxRunLength/obstacle ratio derinys šiam grid dydžiui iš viso įmanomas.");
    }

    /**
     * VIENAS pilnas generavimo bandymas: paleidžia solve() nuo atsitiktinio
     * kraštinio taško, ir jei pavyksta rasti pilną sprendimą — patikrina, ar
     * jis atitinka duotos pakopos kliūčių tankio IR kokybės (meetsQuality)
     * reikalavimus. Jei ne — grąžina null (attempt "iššvaistytas", kviečiantis
     * ciklas bandys su kitu seed'u).
     *
     * maxObstaclesAllowed apskaičiuojamas IŠ ANKSTO (prieš solve()), kad
     * solve() galėtų nukirpti šakas, kurios jau viršijo ribą, NELAUKDAMOS
     * pilno sprendimo — tai svarbus greitinimo triukas, bet PASTABA: ši riba
     * yra tik VIRŠUTINĖ ir GLOBALI (visam grid'ui), ji NIEKAIP neriboja, KUR
     * konkrečiai tos kliūtys atsiranda.
     */
    private Level attempGeneration(Random random, int maxRunLength, int gridSize, int totalCells, QualityTier tier) {

        boolean[][] painted = new boolean[gridSize][gridSize];
        boolean[][] obstacle = new boolean[gridSize][gridSize];
        boolean[][] visitedBuf = new boolean[gridSize][gridSize];
        ArrayDeque<Position> queueBuf = new ArrayDeque<>(gridSize * gridSize);

        Position start = randomBoundaryPosition(random, gridSize);
        painted[start.x()][start.y()] = true;

        List<Direction> path = new ArrayList<>();
        int[] stepsCounter = {0};

        // Jei kokybės pakopa reikalauja obstacle ratio, žinome VIRŠUTINĘ ribą iš anksto -
        // galime nukirpti šakas, kurios jau viršijo maksimalų leidžiamą kliūčių skaičių,
        // net neieškodami toliau. Jei ratio netikrinamas (NONE), riba neaktyvi (-1).
        int maxObstaclesAllowed = tier.enforceObstacleRatio
                ? (int) Math.floor(maxObstacleRatio(gridSize) * totalCells)
                : -1;

        boolean success = solve(start, null, painted, obstacle,
                1, 0, maxRunLength, gridSize, totalCells,
                random, path, stepsCounter, visitedBuf, queueBuf, maxObstaclesAllowed);

        if(!success) return null;

        // Post-factum patikra: ar GALUTINIS kliūčių skaičius pateko į [min,max] ratio langą.
        // Kadangi solve() turi tik VIRŠUTINĘ ribą (maxObstaclesAllowed), ŽEMUTINĖ riba
        // (minObstacleRatio) NIEKAIP neįtakoja paieškos eigos — ji tik atmeta sprendimus
        // POST-FACTUM, jei kliūčių išėjo per mažai. Tai reiškia, kad tankiose/didelėse
        // grid'uose, kur natūraliai gaunasi mažai priverstinių kliūčių, DAUG bandymų gali
        // būti atmesta būtent dėl per mažo ratio, o ne dėl kokybės (turnRatio) — verta į tai
        // atsižvelgti derinant konstantas (žr. pasiūlymus pokalbio pabaigoje).
        if (tier.enforceObstacleRatio) {
            int obstacleCount = countObstacles(obstacle, gridSize);
            double ratio = (double) obstacleCount / totalCells;
            if (ratio < minObstacleRatio(gridSize) || ratio > maxObstacleRatio(gridSize)) {
                return null;
            }
        }

        if (!meetsQuality(path, tier)) {
            return null;
        }

        return new Level(gridSize, gridSize, start, collectObstacles(obstacle, gridSize), path);
    }

    // Suskaičiuoja kliūtis
    private int countObstacles(boolean[][] obstacle, int gridSize) {
        int count = 0;
        for (int x = 0; x < gridSize; x++) {
            for (int y = 0; y < gridSize; y++) {
                if (obstacle[x][y]) count++;
            }
        }
        return count;
    }

    /**
     * ŠIRDIS: rekursinis backtracking DFS. Kiekvienas kvietimas atstovauja
     * VIENĄ žaidėjo poziciją (current) su jau žinoma istorija (painted,
     * obstacle, path iki šiol). Metodas bando visas kryptis (Warnsdorff
     * tvarka) ir visus galimus run'o ilgius kiekvienai krypčiai (svertinė
     * atsitiktinė tvarka), rekursyviai eidamas gilyn, kol arba (a) grid'as
     * pilnai užpildytas (return true), arba (b) visos šakos išsemtos šiame
     * lygyje (return false → kviečiantysis bando kitą kandidatą arba pats
     * backtrack'ina).
     *
     * Du apsaugos mechanizmai nuo "amžino kabėjimo" tankiuose grid'uose:
     *   - stepsCounter — bendras solve() iškvietimų skaičius VISAM bandymui
     *     (ne tik šiai šakai) — kai viršijamas MAX_BACKTRACK_STEPS_PER_ATTEMPT,
     *     VISAS bandymas nutraukiamas (grąžinama false per visą call stack'ą).
     *   - path.size() riba (MAX_PATH_LENGTH_MULTIPLIER * totalCells) — apsauga
     *     nuo scenarijaus, kai daug vienetinių žingsnių "užpildo" path'ą, bet
     *     realiai nejuda pirmyn.
     */
    private boolean solve(Position current, Direction lastDirection,
                          boolean[][] painted, boolean[][] obstacle,
                          int paintedCount, int obstacleCount,
                          int maxRunLength, int gridSize, int totalCells,
                          Random random, List<Direction> path, int[] stepsCounter,
                          boolean[][] visitedBuf, ArrayDeque<Position> queueBuf,
                          int maxObstaclesAllowed) {

        if (++stepsCounter[0] > MAX_BACKTRACK_STEPS_PER_ATTEMPT) {
            return false;
        }

        if (path.size() > totalCells * MAX_PATH_LENGTH_MULTIPLIER) {
            return false;
        }

        if (paintedCount + obstacleCount == totalCells) {
            return true; // visi langeliai turi statusą - baigėme!
        }

        // Kryptys rikiuojamos Warnsdorff'o tvarka (žr. metodo komentarą žemiau) —
        // ŠI eiliškumas yra pagrindinis veiksnys, LEMIANTIS kuria kryptimi takas
        // "eina pirmas" ir todėl kuri grid'o dalis užpildoma anksčiau/vėliau.
        List<Direction> candidates = warnsdorffOrderedDirections(random, lastDirection, painted, obstacle, current, gridSize);

        for (Direction direction : candidates) {
            int trueMaxRun = trueMaxRun(obstacle, current, direction, gridSize);
            if (trueMaxRun == 0) continue;

            List<Integer> candidateLengths = orderedRunLengths(painted, current, direction, trueMaxRun, maxRunLength, random);

            for (int runLength : candidateLengths) {

                // Jei bandomas runLength TRUMPESNIS už trueMaxRun (natūralią sieną/kliūtį
                // ta kryptimi), tai reiškia, kad ties runEnd+1 bus PASTATYTA NAUJA kliūtis —
                // takas "sąmoningai" sustoja anksčiau, nei galėtų.
                boolean placedObstacle = runLength < trueMaxRun;

                // Ankstyvas nukirpimas: jei šitas žingsnis pareikalautų naujos kliūties,
                // o jau esame ties (ar virš) leidžiamos kliūčių ribos - net nebandom,
                // nes rezultatas vis tiek bus atmestas post-factum.
                if (placedObstacle && maxObstaclesAllowed >= 0 && obstacleCount + 1 > maxObstaclesAllowed) {
                    continue;
                }

                List<Position> newlyPainted = new ArrayList<>();
                Position runEnd = current;
                for (int i = 0; i < runLength; i++) {
                    runEnd = runEnd.move(direction);
                    if (!painted[runEnd.x()][runEnd.y()]) {
                        painted[runEnd.x()][runEnd.y()] = true;
                        newlyPainted.add(runEnd);
                    }
                }

                // Jei šis run'as nieko naujo nenudažo IR nededa naujos kliūties - tai
                // visiškai bevertis žingsnis (tik švaisto path/step biudžetą), praleidžiam.
                if (newlyPainted.isEmpty() && !placedObstacle) {
                    continue; // newlyPainted tuščias, tad painted[][] niekas nepaliesta - grąžinti nereikia
                }

                Position obstaclePos = null;
                if (placedObstacle) {
                    obstaclePos = runEnd.move(direction);
                    obstacle[obstaclePos.x()][obstaclePos.y()] = true;
                }

                path.add(direction);

                // Kritinė optimizacija: PRIEŠ gilinantis rekursija, BFS patikriname, ar
                // likusi nenudažyta/ne-kliūtis grid'o dalis vis dar PASIEKIAMA iš runEnd.
                // Be šios patikros DFS galėtų nueiti giliai į šaką, kuri (dėl neatsargiai
                // pastatytos kliūties) atskyrė dalį grid'o į nepasiekiamą "salą", ir tik
                // daug žingsnių vėliau tai atrastų per backtracking — tai labai brangu.
                boolean reachable = isRemainingReachable(runEnd, painted, obstacle, gridSize, visitedBuf, queueBuf);
                boolean solved = false;
                if (reachable) {
                    solved = solve(
                            runEnd, direction, painted, obstacle,
                            paintedCount + newlyPainted.size(),
                            obstacleCount + (placedObstacle ? 1 : 0),
                            maxRunLength, gridSize, totalCells,
                            random, path, stepsCounter, visitedBuf, queueBuf,
                            maxObstaclesAllowed
                    );
                }

                if (solved) {
                    return true; // PIRMAS rastas pilnas sprendimas iškart grąžinamas — tolesnės
                    // alternatyvos (kitos kryptys/ilgiai) net nebebandomos. Dėl to konkretaus
                    // levelNumber+attempt rezultatas yra iš esmės "pirmas ką Warnsdorff+svertinis
                    // atsitiktinumas užklysta", o ne "geriausias iš kelių variantų".
                }

                // UNDO - grąžiname grid'ą tiksliai į būseną prieš šį žingsnį
                path.remove(path.size() - 1);
                if (placedObstacle) {
                    obstacle[obstaclePos.x()][obstaclePos.y()] = false;
                }
                for (Position p : newlyPainted) {
                    painted[p.x()][p.y()] = false;
                }

                // Jei jau viršyta žingsnių riba - nebeprasminga tęsti gilyn šioje šakoje
                if (stepsCounter[0] > MAX_BACKTRACK_STEPS_PER_ATTEMPT) {
                    return false;
                }
            }
        }

        return false;
    }

    /**
     * Warnsdorff'o euristika (PATAISYTA): kryptys rūšiuojamos pagal tai, kiek REALIAI
     * dar NENUDAŽYTŲ langelių liko ta kryptimi iki sienos/kliūties - o ne pagal žalią
     * atstumą iki sienos (kaip buvo anksčiau). Kryptis, vedanti į zoną, kurioje beveik
     * viskas jau nudažyta, gauna mažą "free" skaičių ir bus bandoma PIRMA - taip
     * algoritmas linkęs pirmiau užbaigti jau beveik pilnas zonas, o ne palikti jas
     * "kišenėmis" galui, kai jos gali tapti nepasiekiamos.
     *
     * ŠALUTINIS EFEKTAS (svarbu suprasti nuobodumo/netolygumo problemai): kadangi
     * ši euristika VISADA renkasi labiausiai "suspaustą" kryptį pirma, ji linkusi
     * PIRMA užpildyti grid'o kraštus/kampus (kur natūraliai mažiau laisvės dėl
     * sienų), o DIDELES ATVIRAS zonas (dažniausiai — grid'o VIDURĮ, ypač didesniuose
     * grid'uose) PALIKTI PASKUTINEI. Kai takas pagaliau pasiekia tą vidurinę zoną,
     * ten dar lieka daug neapdorotos vietos vienu metu — todėl būtent ten susikaupia
     * didžioji dalis "priverstinių" kliūčių (kai obstacle biudžetas dar neišnaudotas)
     * arba, priešingai, didelis TUŠČIAS neužpildytas plotas (kai obstacle biudžetas
     * jau išnaudotas ir belieka tik ilgi run'ai). Tai ir yra pagrindinė struktūrinė
     * priežastis, kodėl vidury grid'o matote arba kliūčių sankaupas, arba dideles
     * tuščias sritis.
     */
    private List<Direction> warnsdorffOrderedDirections(Random random, Direction lastDirection,
                                                        boolean[][] painted, boolean[][] obstacle,
                                                        Position current, int gridSize) {
        List<Direction> directions = new ArrayList<>(List.of(Direction.values()));
        if (lastDirection != null) {
            directions.remove(lastDirection.opposite());
        }
        Collections.shuffle(directions, random); // pirma sumaišom, kad vienodo "score" atveju tvarka atsitiktinė

        // SVARBU: kryptys su 0 laisvų langelių (visas koridorius jau nudažytas) NIEKADA
        // neturi būti renkamos pirma - jos neduoda jokios naudos. Todėl pirmas rikiavimo
        // raktas yra "ar apskritai yra bent 1 laisvas langelis" (netušti pirma), o tik
        // TARP tų, kur yra nauda, taikoma klasikinė Warnsdorff tvarka (mažiausiai
        // laisvės pirma).
        directions.sort(Comparator
                .<Direction>comparingInt(d -> freeCellsInDirection(painted, obstacle, current, d, gridSize) == 0 ? 1 : 0)
                .thenComparingInt(d -> freeCellsInDirection(painted, obstacle, current, d, gridSize)));
        return directions;
    }

    /**
     * Kiek NENUDAŽYTŲ (laisvų) langelių yra ta kryptimi iki sienos/kliūties.
     * Tai ir yra tikroji Warnsdorff'o "laisvės laipsnio" reikšmė šiam uždaviniui.
     */
    private int freeCellsInDirection(boolean[][] painted, boolean[][] obstacle,
                                     Position from, Direction direction, int gridSize) {
        int count = 0;
        Position pos = from;
        while (true) {
            pos = pos.move(direction);
            if (!pos.isInBounds(gridSize, gridSize)) break;
            if (obstacle[pos.x()][pos.y()]) break;
            if (!painted[pos.x()][pos.y()]) count++;
        }
        return count;
    }

    /**
     * BFS patikra: ar iš pozicijos `from` galima pasiekti VISUS langelius, kurie
     * dar nėra nei nudažyti, nei kliūtys. Naudoja iš anksto perduotus buferius
     * (visitedBuf, queueBuf), kad NEALOKUOTŲ naujų masyvų kiekviename solve()
     * žingsnyje (kai grid'as gali būti tikrinamas tūkstančius kartų per bandymą,
     * tai reikšminga optimizacija).
     */
    private boolean isRemainingReachable(Position from, boolean[][] painted, boolean[][] obstacle,
                                         int gridSize, boolean[][] visitedBuf, ArrayDeque<Position> queueBuf) {
        for (boolean[] row : visitedBuf) Arrays.fill(row, false);
        queueBuf.clear();

        queueBuf.add(from);
        visitedBuf[from.x()][from.y()] = true;

        while (!queueBuf.isEmpty()) {
            Position p = queueBuf.poll();
            for (Direction d : Direction.values()) {
                Position next = p.move(d);
                if (!next.isInBounds(gridSize, gridSize)) continue;
                if (visitedBuf[next.x()][next.y()]) continue;
                if (obstacle[next.x()][next.y()]) continue; // kliūtys blokuoja BFS
                visitedBuf[next.x()][next.y()] = true;
                queueBuf.add(next);
            }
        }

        for (int x = 0; x < gridSize; x++) {
            for (int y = 0; y < gridSize; y++) {
                if (!painted[x][y] && !obstacle[x][y] && !visitedBuf[x][y]) {
                    return false;
                }
            }
        }
        return true;
    }

    // Atsitiktinė pradžios pozicija BET KURIOJE iš 4 grid'o kraštinių (ne kampuose
    // specialiai neišskirta — tiesiog atsitiktinis taškas ant pasirinktos kraštinės).
    private Position randomBoundaryPosition(Random random, int gridSize) {
        int side = random.nextInt(4); // 0=viršus, 1=apačia, 2=kairė, 3=dešinė
        return switch (side) {
            case 0 -> new Position(random.nextInt(gridSize), 0);
            case 1 -> new Position(random.nextInt(gridSize), gridSize - 1);
            case 2 -> new Position(0, random.nextInt(gridSize));
            default -> new Position(gridSize - 1, random.nextInt(gridSize));
        };
    }

    // Kiek langelių iš viso galima nueiti duota kryptimi, kol atsitrenkiama į
    // sieną ar JAU ESAMĄ kliūtį (NEPRIKLAUSOMAI nuo maxRunLength ar painted būsenos —
    // tai "fizinė" riba, ne dizaino riba).
    private int trueMaxRun(boolean[][] obstacle, Position from, Direction direction, int gridSize) {
        int count = 0;
        Position pos = from;
        while (true) {
            pos = pos.move(direction);
            if (!pos.isInBounds(gridSize, gridSize)) break;
            if (obstacle[pos.x()][pos.y()]) break;
            count++;
        }
        return count;
    }

    /**
     * Run'o ilgio kandidatai (PATAISYTA tvarka): PIRMIAUSIA bandomas PILNAS trueMaxRun
     * (jei jis tenkina maxRunLength arba yra vienintelė galimybė pasiekti sieną/kliūtį be
     * naujos kliūties) - tai pigiausias ėjimas, nereikalaujantis naujos obstacle, taigi
     * niekada neatima iš mūsų obstacle biudžeto ir sparčiausiai užpildo grid'ą.
     * Tik jei tai neduoda sprendimo (backtrack), bandomi trumpesni run'ai mažėjančia tvarka.
     *
     * PASTABA dėl "within"/"outside" atskyrimo: `within` — ilgiai iki maxRunLength
     * (imtinai) — bandomi PRIEŠ `outside` (ilgesni už maxRunLength). Kiekviena grupė
     * VIDUJE tvarkoma weightedShuffleByLength (svertinis atsitiktinumas, ne griežta
     * mažėjanti tvarka) — todėl KIEKVIENOJE grupėje ilgesni ilgiai yra LABIAU tikėtini,
     * bet ne garantuoti, pirmi.
     */
    private List<Integer> orderedRunLengths(boolean[][] painted, Position current,
                                            Direction direction, int trueMaxRun,
                                            int maxRunLength, Random random) {

        int[] withinBuf = new int[trueMaxRun];
        int[] outsideBuf = new int[trueMaxRun];
        int withinCount = 0;
        int outsideCount = 0;

        Position probe = current;
        for (int len = 1; len <= trueMaxRun; len++) {
            probe = probe.move(direction);
            boolean valid;
            if (len == trueMaxRun) {
                valid = true;
            } else {
                // Tarpiniai ilgiai leidžiami TIK jei langelis IŠ KARTO UŽ jų dar nenudažytas —
                // priešingu atveju sustojimas ties `len` tiesiog padalintų vieną jau nudažytą
                // ruožą nauja kliūtimi be jokios naudos (nes toliau vis tiek yra nudažyta zona).
                Position beyond = probe.move(direction);
                valid = !painted[beyond.x()][beyond.y()];
            }
            if (!valid) continue;

            if (len <= maxRunLength) {
                withinBuf[withinCount++] = len;
            } else {
                outsideBuf[outsideCount++] = len;
            }
        }

        int[] within = Arrays.copyOf(withinBuf, withinCount);
        int[] outside = Arrays.copyOf(outsideBuf, outsideCount);

        within = weightedShuffleByLength(within, random);
        outside = weightedShuffleByLength(outside, random);

        List<Integer> ordered = new ArrayList<>(within.length + outside.length);
        for (int v : within) ordered.add(v);
        for (int v : outside) ordered.add(v);
        return ordered;
    }

    /**
     * Svertinis (weighted) atsitiktinis perrikiavimas: kiekvieno `length` svoris =
     * pats `length` (t.y. ilgesni run'ai turi PROPORCINGAI didesnę tikimybę būti
     * ištraukti anksčiau — tai NĖRA vienoda tikimybė visiems ilgiams). Tai reiškia,
     * kad IŠ ESMĖS algoritmas linkęs rinktis ilgiausius įmanomus run'us dažniau nei
     * trumpus — todėl take dominuoja ilgi tiesūs ruožai, o trumpi/vidutiniai ilgiai
     * (kurie sukurtų daugiau "smulkesnių" posūkių) yra proporcingai reti.
     *
     * (Klasikinis "reservoir"-tipo svertinis ėmimas be grąžinimo: kiekviename žingsnyje
     * traukiama iš likusio pool'o proporcingai jo svoriui, ištrauktas elementas pašalinamas.)
     */
    private int[] weightedShuffleByLength(int[] lengths, Random random) {
        int n = lengths.length;
        if (n <= 1) return lengths;

        int[] pool = lengths.clone();
        int[] result = new int[n];
        int poolSize = n;

        double totalWeight = 0.0;
        for (int v : pool) totalWeight += v;

        for (int r = 0; r < n; r++) {
            double roll = random.nextDouble() * totalWeight;
            double cumulative = 0.0;
            int chosen = poolSize - 1;
            for (int i = 0; i < poolSize; i++) {
                cumulative += pool[i];
                if (roll <= cumulative) { chosen = i; break; }
            }
            result[r] = pool[chosen];
            totalWeight -= pool[chosen];
            pool[chosen] = pool[--poolSize];
        }
        return result;
    }

    /**
     * Konvertuoja obstacle[][] masyvą į Set<Position> siuntimui per API.
     */
    private Set<Position> collectObstacles(boolean[][] obstacle, int gridSize) {
        Set<Position> result = new HashSet<>();
        for (int x = 0; x < gridSize; x++) {
            for (int y = 0; y < gridSize; y++) {
                if (obstacle[x][y]) {
                    result.add(new Position(x, y));
                }
            }
        }
        return result;
    }
}