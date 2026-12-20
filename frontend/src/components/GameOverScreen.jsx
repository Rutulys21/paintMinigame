import { useState } from "react";
import { submitHighscore } from "../api/gameApi";

const MAX_NAME_LENGTH = 20;

export default function GameOverScreen({
  score,
  levelReached,
  timeTakenSeconds,
  onBackToStart,
}) {
  const [playerName, setPlayerName] = useState("");
  const [status, setStatus] = useState("idle");
  const [errorMessage, setErrorMessage] = useState("");

  const handleSubmit = async (e) => {
    e.preventDefault();

    const trimmedName = playerName.trim();
    if (!trimmedName) {
      setErrorMessage("Įvesk vardą");
      return;
    }
    if (trimmedName.length > MAX_NAME_LENGTH) {
      setErrorMessage(
        `Vardas negali būti ilgesnis ${MAX_NAME_LENGTH} simbolių`,
      );
      return;
    }

    setStatus("submitting");
    setErrorMessage("");

    try {
      await submitHighscore({
        playerName: trimmedName,
        score,
        levelReached,
        timeTakenSeconds,
      });
      setStatus("success");
    } catch {
      setStatus("error");
      setErrorMessage("Nepavyko išsaugoti rezultato");
    }
  };

  return (
    <div className="min-h-screen bg-slate-900 flex flex-col items-center justify-center gap-6">
      <h1 className="text-red-400 text-3xl font-bold">Laikas baigėsi</h1>
      <div className="text-white text-xl">
        <p>Score: {score}</p>
        <p>Pasiektas lygis: {levelReached}</p>
      </div>

      {status === "success" ? (
        <p className="text-emerald-400 font-semibold">
          Rezultatas išsaugotas! 🎉
        </p>
      ) : (
        <form
          onSubmit={handleSubmit}
          className="flex flex-col gap-3 w-full max-w-xs"
        >
          <input
            type="text"
            value={playerName}
            onChange={(e) => setPlayerName(e.target.value)}
            placeholder="Tavo vardas"
            maxLength={MAX_NAME_LENGTH}
            disabled={status === "submitting"}
            className="px-4 py-2 rounded-lg bg-slate-800 text-white border border-slate-700 focus:outline-none focus:border-emerald-500"
          />
          {errorMessage && (
            <p className="text-red-400 text-sm">{errorMessage}</p>
          )}
          <button
            type="submit"
            disabled={status === "submitting"}
            className="px-6 py-2 bg-emerald-500 hover:bg-emerald-600 disabled:opacity-50 text-white font-bold rounded-lg transition-colors"
          >
            {status === "submitting" ? "Siunčiama..." : "Išsaugoti rezultatą"}
          </button>
        </form>
      )}

      <button
        onClick={onBackToStart}
        className="px-6 py-2 bg-slate-700 hover:bg-slate-600 text-white font-bold rounded-lg transition-colors"
      >
        Į pradžią
      </button>
    </div>
  );
}
