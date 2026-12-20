export default function StartScreen({ onStart, onShowLeaderboard }) {
  return (
    <div className="min-h-screen bg-slate-900 flex flex-col items-center justify-center gap-6">
      <h1 className="text-4xl font-bold text-white font-serif">
        Horse Paint puzzle
      </h1>
      <div className="flex gap-4">
        <button
          onClick={onStart}
          className="px-12 py-3 bg-emerald-500 hover:bg-emerald-600 text-white font-bold rounded-lg text-xl font-serif transition-colors"
        >
          Play
        </button>
        <button
          onClick={onShowLeaderboard}
          className="px-3 py-3 bg-slate-700 hover:bg-slate-600 text-white font-bold rounded-lg text-xl font-serif transition-colors"
        >
          Leaderboard
        </button>
      </div>
    </div>
  );
}
``;
