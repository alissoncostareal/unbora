terraform {
  required_version = ">= 1.11"

  required_providers {
    grafana = {
      source  = "grafana/grafana"
      version = "~> 4.0"
    }
  }

  # Mesmo bucket de estado da Cloudflare (veja o README).
  backend "s3" {
    bucket                      = "unbora-terraform"
    key                         = "grafana/terraform.tfstate"
    region                      = "auto"
    use_lockfile                = true
    use_path_style              = true
    skip_credentials_validation = true
    skip_metadata_api_check     = true
    skip_region_validation      = true
    skip_requesting_account_id  = true
    skip_s3_checksum            = true
  }
}

# Endereco e token pelas variaveis GRAFANA_URL e GRAFANA_AUTH, nunca num arquivo.
provider "grafana" {}
