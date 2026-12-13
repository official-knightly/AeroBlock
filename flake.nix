{
  description = "AeroBlock (Polyfrost AeroBlock) pour NixOS";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs = { self, nixpkgs }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs {
        inherit system;
        config.allowUnfree = true;
      };

      aeroblock = pkgs.callPackage ./nix/package.nix { };
    in
    {
      packages.${system} = {
        inherit aeroblock;
        default = aeroblock;
      };

      apps.${system}.default = {
        type = "app";
        program = "${aeroblock}/bin/aeroblock";
      };

      overlays.default = final: prev: {
        aeroblock = final.callPackage ./nix/package.nix { };
      };
    };
}
