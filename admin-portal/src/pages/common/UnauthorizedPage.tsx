import { ShieldAlert } from "lucide-react";
import { useNavigate } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import type { AdminRole } from "@/types/auth";

export function UnauthorizedPage({
  requiredRoles,
  currentRole,
}: {
  requiredRoles: AdminRole[];
  currentRole: AdminRole;
}) {
  const navigate = useNavigate();

  return (
    <Card className="border-destructive/30">
      <CardContent className="flex flex-col items-center justify-center py-16 text-center">
        <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-destructive/15 text-destructive">
          <ShieldAlert className="h-6 w-6" />
        </div>
        <h2 className="mt-4 text-xl font-bold text-foreground">Access Restricted</h2>
        <p className="mt-2 max-w-md text-sm text-muted-foreground">
          This route requires{" "}
          <span className="font-semibold text-foreground">{requiredRoles.join(" or ")}</span>{" "}
          privileges. Your current role is{" "}
          <span className="font-semibold text-foreground">{currentRole}</span>.
        </p>
        <Button className="mt-6" onClick={() => navigate("/dashboard", { replace: true })}>
          Return to Dashboard
        </Button>
      </CardContent>
    </Card>
  );
}
