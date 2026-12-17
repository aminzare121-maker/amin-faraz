package com.amin.v15.tunnelreview;

final class UpdateRules {
 static void validate(String installedPackage,long installedVersion,String installedSigner,String candidatePackage,long candidateVersion,String candidateSigner){
  if(installedPackage==null||installedPackage.isBlank()||!installedPackage.equals(candidatePackage))throw new IllegalArgumentException("package mismatch");
  if(installedVersion<1||candidateVersion<=installedVersion)throw new IllegalArgumentException("version must increase");
  if(installedSigner==null||!installedSigner.matches("[0-9a-f]{64}")||!installedSigner.equals(candidateSigner))throw new IllegalArgumentException("signer mismatch");
 }
}
