import { VideoPlayer } from "@/components/VideoPlayer/VideoPlayer";
import { useQuery } from "@tanstack/react-query";
import { Video } from "@/types";
import { Skeleton } from "@/components/ui/skeleton";

export default function Home() {
  const { data: videos, isLoading } = useQuery<Video[]>({
    queryKey: ['/api/videos']
  });

  if (isLoading) {
    return (
      <div className="bg-primary font-sans text-neutral min-h-screen">
        <div className="max-w-7xl mx-auto px-4 py-8">
          <Skeleton className="h-8 w-1/3 mb-4" />
          <Skeleton className="aspect-video w-full rounded-lg mb-4" />
          <Skeleton className="h-24 w-full mb-4" />
        </div>
      </div>
    );
  }

  if (!videos || videos.length === 0) {
    return (
      <div className="bg-primary font-sans text-neutral min-h-screen flex items-center justify-center">
        <div className="text-center p-8">
          <h1 className="text-xl font-bold mb-4">No videos available</h1>
          <p className="text-muted-foreground">Please check back later.</p>
        </div>
      </div>
    );
  }

  return (
    <div className="bg-primary font-sans text-neutral min-h-screen">
      <VideoPlayer videos={videos} />
    </div>
  );
}
