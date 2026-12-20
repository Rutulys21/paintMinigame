import { useEffect } from "react";
import { getImageUrl } from "../utils/config.js";

const CELL_SIZE = 60; // pixel value;

// destructured values, galima ir GameBoard(props), bet poto visur rasyt reiktu props.levelData...
export default function GameBoard({
  levelData,
  playerPosition,
  paintedCells,
  onMove,
  cellKey,
}) {
  useEffect(() => {
    const handleKeyDown = (e) => {
      if ([`ArrowUp`, `ArrowDown`, `ArrowLeft`, `ArrowRight`].includes(e.key)) {
        e.preventDefault();
        onMove(e.key);
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [onMove]);

  if (!levelData) return;

  const isObstacle = (x, y) => {
    return levelData.obstacles.some((obs) => obs.x === x && obs.y === y);
  };

  const isPainted = (x, y) => {
    return paintedCells.has(cellKey(x, y));
  };

  const isPlayer = (x, y) => {
    return playerPosition && playerPosition.x === x && playerPosition.y === y;
  };

  // Sukuriame 2D masyvą langelių, kad galėtume juos "map'inti" į JSX
  const rows = [];
  for (let y = 0; y < levelData.height; y++) {
    const cells = [];
    for (let x = 0; x < levelData.width; x++) {
      cells.push({ x, y });
    }
    rows.push(cells);
  }

  const backgroundImageUrl = getImageUrl(levelData.imageName);

  return (
    <div
      className="inline-block bg-cover bg-center"
      style={{ backgroundImage: `url(${backgroundImageUrl})` }}
    >
      {rows.map((row, rowIndex) => (
        <div key={rowIndex} className="flex">
          {row.map(({ x, y }) => (
            <div
              key={`${x}-${y}`}
              style={{ width: CELL_SIZE, height: CELL_SIZE }}
              className={`
                                border border-slate-500 relative
                                ${isObstacle(x, y) ? "bg-slate-900/70" : ""}
                                ${!isObstacle(x, y) && isPainted(x, y) ? "bg-transparent" : ""}
                                ${!isObstacle(x, y) && !isPainted(x, y) ? "bg-slate-200" : ""}
                            `}
            >
              {isPlayer(x, y) && (
                <div className="absolute inset-0 flex items-center justify-center">
                  <div className="w-8 h-8 rounded-full bg-blue-600 shadow-lg" />
                </div>
              )}
            </div>
          ))}
        </div>
      ))}
    </div>
  );
}
