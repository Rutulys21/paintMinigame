import { LOW_TIME_THRESHOLD } from "../hooks/useTimer";

export default function Timer({ secondsLeft }) {
  const isLow = secondsLeft <= LOW_TIME_THRESHOLD;

  return (
    <div
      className={`text-xl font-bold tabular-nums ${isLow ? "text-red-500" : "text-white"}`}
    >
      {secondsLeft}
    </div>
  );
}
