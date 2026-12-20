import { useEffect, useState } from "react";
import { fetchTopHighscores } from "../api/gameApi";

export default function Leaderboard({ onBack }) {
  const [highscores, setHighscores] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    fetchTopHighscores()
      .then(setHighscores)
      .catch(() => setError("Nepavyko gauti duomenų"))
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="min-h-screen bg-slate-900 flex flex-col justify-center gap-6 p-4 items-center">
      <h1 className="text-white text-3xl font-bold">Leaderboard</h1>

      {loading && <p className="text-slate-400">Kraunama...</p>}
      {error && <p className="text-red-400">{error}</p>}

      {!loading && !error && (
        <table className="w-full max-w-md text-white">
          <thead>
            <tr className="border-b border-slate-700 text-center">
              <th className="py-2 px-3">#</th>
              <th className="py-2 px-3">Vardas</th>
              <th className="py-2 px-3">Score</th>
              <th className="py-2 px-3">Lygis</th>
            </tr>
          </thead>
          <tbody>
            {highscores.length === 0 && (
              <tr>
                <td colSpan={4} className="py-4 text-center text-slate-400">
                  Rezultatų dar nėra
                </td>
              </tr>
            )}
            {highscores.map((entry, index) => (
              <tr
                key={entry.id}
                className="border-b border-slate-800 text-center"
              >
                <td className="py-2 px-3">{index + 1}</td>
                <td className="py-2 px-3">{entry.playerName}</td>
                <td className="py-2 px-3">{entry.score}</td>
                <td className="py-2 px-3">{entry.levelReached}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <button
        onClick={onBack}
        className="text-white rounded-xl bg-slate-700 hover:bg-slate-600 px-6 py-2 font-bold transition-colors"
      >
        Atgal
      </button>
    </div>
  );
}
