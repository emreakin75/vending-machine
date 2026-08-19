import type { Metadata } from "next";
import { VendingExperience } from "./vending-experience";

export const metadata: Metadata = {
  title: "Vending machine",
};

export default async function VendingPage(
  props: PageProps<"/vending/[machineId]">,
) {
  const { machineId } = await props.params;
  return <VendingExperience machineId={machineId} />;
}
