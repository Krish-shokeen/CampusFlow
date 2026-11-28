import { ArrowLeft, Layers } from "lucide-react";
import { useNavigate } from "react-router-dom";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";

interface PhasePlaceholderPageProps {
  title: string;
  phase: string;
  description: string;
}

export function PhasePlaceholderPage({ title, phase, description }: PhasePlaceholderPageProps) {
  const navigate = useNavigate();

  return (
    <Card>
      <CardContent className="flex flex-col items-center justify-center py-16 text-center">
        <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-primary/10 text-primary">
          <Layers className="h-6 w-6" />
        </div>
        <Badge variant="outline" className="mt-4">
          Scheduled for {phase}
        </Badge>
        <h2 className="mt-3 text-xl font-bold text-foreground">{title}</h2>
        <p className="mt-2 max-w-md text-sm text-muted-foreground">{description}</p>
        <Button variant="outline" className="mt-6" onClick={() => navigate("/dashboard")}>
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Dashboard</span>
        </Button>
      </CardContent>
    </Card>
  );
}
