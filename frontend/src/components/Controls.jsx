export default function Controls() {
  return (
    <div className="text-center mt-6">
      <h2 className="text-white text-xl font-bold mb-4">Game Controls</h2>

      <div className="grid grid-cols-4 gap-6">
        <div className="flex flex-col items-center">
          <span className="text-white text-bold text-2xl">←</span>
          <p className="text-white">Move Left</p>
        </div>
        <div className="flex flex-col items-center">
          <span className="text-white text-bold text-2xl">→</span>
          <p className="text-white">Move Right</p>
        </div>
        <div className="flex flex-col items-center">
          <span className="text-white text-bold text-2xl">↑</span>
          <p className="text-white">Move Up</p>
        </div>
        <div className="flex flex-col items-center">
          <span className="text-white text-bold text-2xl">↓</span>
          <p className="text-white">Move Down</p>
        </div>
      </div>
    </div>
  );
}
