import type { LucideIcon } from "lucide-react";
import { Card, CardContent } from "@/components/ui/card";
import { cn } from "@/utils/cn";

interface StatCardProps {
  title: string;
  value: number | string;
  subtitle?: string;
  icon: LucideIcon;
  accent?: "primary" | "secondary" | "warning" | "success";
}

export function StatCard({
  title,
  value,
  subtitle,
  icon: Icon,
  accent = "primary",
}: StatCardProps) {
  return (
    <Card className="transition-shadow hover:shadow-md">
      <CardContent className="p-5">
        <div className="flex items-start justify-between">
          <div>
            <p className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
              {title}
            </p>
            <p className="mt-2 text-2xl font-bold tracking-tight text-foreground">{value}</p>
            {subtitle && (
              <p className="mt-1 text-xs text-muted-foreground">{subtitle}</p>
            )}
          </div>
          <div
            className={cn(
              "flex h-10 w-10 items-center justify-center rounded-lg",
              accent === "primary" && "bg-primary/10 text-primary",
              accent === "secondary" && "bg-secondary/15 text-secondary",
              accent === "warning" && "bg-amber-500/15 text-amber-600 dark:text-amber-400",
              accent === "success" && "bg-emerald-500/15 text-emerald-600 dark:text-emerald-400"
            )}
          >
            <Icon className="h-5 w-5" />
          </div>
        </div>
      </CardContent>
    </Card>
  );
}
