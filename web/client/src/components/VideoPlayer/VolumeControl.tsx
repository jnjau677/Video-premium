import { useState } from "react";

interface VolumeControlProps {
  volume: number;
  isMuted: boolean;
  onVolumeChange: (value: number) => void;
  toggleMute: () => void;
}

export function VolumeControl({ 
  volume, 
  isMuted, 
  onVolumeChange, 
  toggleMute 
}: VolumeControlProps) {
  const [isSliderVisible, setIsSliderVisible] = useState(false);
  
  const getVolumeIcon = () => {
    if (isMuted || volume === 0) {
      return "volume_off";
    } else if (volume < 0.5) {
      return "volume_down";
    } else {
      return "volume_up";
    }
  };

  return (
    <div 
      className="volume-control flex items-center gap-2"
      onMouseEnter={() => setIsSliderVisible(true)}
      onMouseLeave={() => setIsSliderVisible(false)}
    >
      <button className="volume-btn text-white" onClick={toggleMute}>
        <span className="material-icons">{getVolumeIcon()}</span>
      </button>
      <input 
        type="range" 
        className={`volume-slider appearance-none bg-secondary h-1 rounded transition-all duration-200 ${
          isSliderVisible ? 'w-0 sm:w-16 md:w-24 opacity-0 sm:opacity-100' : 'w-0 opacity-0'
        }`} 
        min="0" 
        max="1" 
        step="0.01"
        value={isMuted ? 0 : volume}
        onChange={(e) => onVolumeChange(parseFloat(e.target.value))}
        style={{
          background: `linear-gradient(to right, #3b82f6 0%, #3b82f6 ${isMuted ? 0 : volume * 100}%, #475569 ${isMuted ? 0 : volume * 100}%, #475569 100%)`
        }}
      />
    </div>
  );
}
