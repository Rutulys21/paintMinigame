import { useEffect, useState, useRef } from "react";
import { useGameLogic } from "./hooks/useGameLogic";
import { useTimer, LOW_TIME_THRESHOLD } from "./hooks/useTimer";
import GameBoard from "./components/GameBoard";
import StartScreen from "./components/StartScreen";
import Leaderboard from "./components/Leaderboard";
import Timer from "./components/Timer";
import GameOverScreen from "./components/GameOverScreen";
import Controls from "./components/Controls";
import { getImageUrl } from "./utils/config.js";

const PHASES = {
  START: "start",
  PLAYING: "playing",
  GAMEOVER: "gameover",
  LEADERBOARD: "leaderboard",
};

const LEVEL_TIME = 250;
const LEVEL_TRANSITION_DELAY_MS = 1500;

function App() {
  const [phase, setPhase] = useState(PHASES.START);
  const [elapsedSeconds, setElapsedSeconds] = useState(0);
  const startTimeRef = useRef(null);

  const {
    levelData,
    playerPosition,
    paintedCells,
    score,
    levelComplete,
    loadLevel,
    nextLevel,
    resetGame,
    movePlayer,
    cellKey,
    addScore,
  } = useGameLogic();

  const handleTimeUp = () => {
    if (startTimeRef.current) {
      setElapsedSeconds(Math.floor((Date.now() - startTimeRef.current) / 1000));
    }
    setPhase(PHASES.GAMEOVER);
  };

  const {
    secondsLeft,
    start: startTimer,
    stop: stopTimer,
  } = useTimer(handleTimeUp);

  const handleStart = async () => {
    resetGame();
    setPhase(PHASES.PLAYING);

    await loadLevel(1);

    startTimeRef.current = Date.now();
    startTimer(LEVEL_TIME);
  };

  useEffect(() => {
    if (!levelComplete) return;

    stopTimer();
    const elapsedMilliseconds = Date.now() - startTimeRef.current;
    const elapsedSeconds = Math.floor(elapsedMilliseconds / 1000);
    const BASE_SCORE = 100;
    const BONUS_PER_SECOND = 10;
    const bonus = Math.max(0, (LEVEL_TIME - elapsedSeconds) * BONUS_PER_SECOND);

    addScore(BASE_SCORE + bonus);

    let cancelled = false;

    const timeoutId = setTimeout(async () => {
      await nextLevel();
      if (!cancelled) {
        startTimeRef.current = Date.now();
        startTimer(LEVEL_TIME);
      }
    }, LEVEL_TRANSITION_DELAY_MS);

    return () => {
      cancelled = true;
      clearTimeout(timeoutId);
    };
  }, [levelComplete, stopTimer, nextLevel, startTimer, addScore]);

  if (phase === PHASES.START) {
    return (
      <StartScreen
        onStart={handleStart}
        onShowLeaderboard={() => setPhase(PHASES.LEADERBOARD)}
      ></StartScreen>
    );
  }

  if (phase === PHASES.LEADERBOARD) {
    return <Leaderboard onBack={() => setPhase(PHASES.START)}></Leaderboard>;
  }

  if (phase === PHASES.GAMEOVER) {
    return (
      <GameOverScreen
        score={score}
        levelReached={levelData?.level ?? 1}
        timeTakenSeconds={elapsedSeconds}
        onBackToStart={() => setPhase(PHASES.START)}
      ></GameOverScreen>
    );
  }

  return (
    <div className="min-h-screen flex bg-slate-900">
      <div
        className={`flex-1 relative overflow-hidden transition-opacity ${
          secondsLeft <= LOW_TIME_THRESHOLD ? "opacity-100" : "opacity-0"
        }`}
      >
        <img
          src={getImageUrl("watchoutbro")}
          className="w-md h-full object-cover object-bottom"
          alt=""
        />

        <div className="absolute inset-0 flex items-end">
          <div className="w-md flex justify-center pb-40 px-4">
            <img
              src={getImageUrl("warning")}
              className="max-w-md w-full object-contain"
              alt=""
            ></img>
          </div>
        </div>
      </div>

      <div className="flex flex-col items-center justify-center px-8">
        <div className="flex items-center gap-8 text-white text-xl font-bold mb-4">
          <p>Level: {levelData?.level ?? 1}</p>
          <p>Score: {score}</p>
          <Timer secondsLeft={secondsLeft} />
        </div>

        <div className="relative">
          <GameBoard
            levelData={levelData}
            playerPosition={playerPosition}
            paintedCells={paintedCells}
            onMove={movePlayer}
            cellKey={cellKey}
          />
        </div>

        <div className="relative mt-6">
          {levelComplete && (
            <p
              className="absolute -top-8 left-1/2 -translate-x-1/2
                        text-emerald-400 text-xl font-bold whitespace-nowrap"
            >
              Lygis įveiktas
            </p>
          )}
          <Controls />
        </div>
      </div>

      <div
        className={`flex-1 flex justify-end relative overflow-hidden transition-opacity ${
          secondsLeft <= LOW_TIME_THRESHOLD ? "opacity-100" : "opacity-0"
        }`}
      >
        <img
          src={getImageUrl("watchoutbro")}
          className="w-md h-full object-cover object-bottom"
          alt=""
        />

        <div className="absolute inset-0 flex items-end justify-end">
          <div className="w-md flex justify-center pb-40 px-4">
            <img
              src={getImageUrl("warning")}
              className="max-w-md w-full object-contain"
              alt=""
            />
          </div>
        </div>
      </div>
    </div>
  );
}

export default App;
